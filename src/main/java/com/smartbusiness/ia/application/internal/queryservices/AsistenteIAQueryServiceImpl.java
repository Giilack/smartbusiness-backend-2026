package com.smartbusiness.ia.application.internal.queryservices;

import com.smartbusiness.ia.domain.model.queries.ConsultarAsistenteQuery;
import com.smartbusiness.ia.domain.model.queries.ObtenerAlertasDemandaQuery;
import com.smartbusiness.ia.domain.model.queries.ObtenerAlertasStockQuery;
import com.smartbusiness.ia.domain.model.valueobjects.AlertaDemanda;
import com.smartbusiness.ia.domain.model.valueobjects.AlertaStock;
import com.smartbusiness.ia.domain.services.AsistenteIAQueryService;
import com.smartbusiness.ia.domain.services.DeteccionAnomaliaQueryService;
import com.smartbusiness.ia.domain.services.RecomendacionQueryService;
import com.smartbusiness.shared.domain.exceptions.AccesoNoAutorizadoException;
import com.smartbusiness.shared.infrastructure.tenant.TenantContext;
import com.smartbusiness.ventas.domain.model.aggregates.Venta;
import com.smartbusiness.ventas.infrastructure.persistence.jpa.repositories.VentaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import com.smartbusiness.ia.infrastructure.gemini.GeminiClient;
import com.smartbusiness.shared.domain.exceptions.DatoInvalidoException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** Asistente Gemini con contexto aislado por negocio activo. */
@Service
@Transactional(readOnly = true)
public class AsistenteIAQueryServiceImpl implements AsistenteIAQueryService {

    private final RecomendacionQueryService recomendacionQueryService;

    private final DeteccionAnomaliaQueryService deteccionAnomaliaQueryService;

    private final VentaRepository ventaRepository;
    private final GeminiClient geminiClient;
    private final ContextoEmpresarialService contextoEmpresarial;

    public AsistenteIAQueryServiceImpl(RecomendacionQueryService recomendacionQueryService,
            DeteccionAnomaliaQueryService deteccionAnomaliaQueryService,
            VentaRepository ventaRepository, GeminiClient geminiClient,
            ContextoEmpresarialService contextoEmpresarial) {
        this.recomendacionQueryService = recomendacionQueryService;
        this.deteccionAnomaliaQueryService = deteccionAnomaliaQueryService;
        this.ventaRepository = ventaRepository;
        this.geminiClient = geminiClient;
        this.contextoEmpresarial = contextoEmpresarial;
    }


    public String construirContextoNegocio() {
        List<AlertaStock> alertasStock = recomendacionQueryService.handle(new ObtenerAlertasStockQuery());
        List<AlertaDemanda> alertasDemanda = deteccionAnomaliaQueryService.handle(new ObtenerAlertasDemandaQuery());

        StringBuilder contexto = new StringBuilder();

        if (!alertasStock.isEmpty()) {
            contexto.append("Alertas de stock:\n");
            contexto.append(alertasStock.stream().limit(100)
                    .map(a -> String.format("- %s: stock %d, %.1f días restantes estimados (%s)",
                            a.getNombreProducto(), a.getStockActual(), a.getDiasRestantesEstimados(), a.getNivel()))
                    .collect(Collectors.joining("\n")));
            contexto.append("\n");
        }

        if (!alertasDemanda.isEmpty()) {
            contexto.append("Cambios de demanda detectados:\n");
            contexto.append(alertasDemanda.stream().limit(100)
                    .map(a -> String.format("- %s: variación %.1f%% (%s)",
                            a.getNombreProducto(), a.getVariacionPorcentual(), a.getTipo()))
                    .collect(Collectors.joining("\n")));
        }

        return contexto.length() == 0 ? "Sin alertas relevantes en este momento." : contexto.toString();
    }

    @Override
    public String handle(ConsultarAsistenteQuery query) {
        String pregunta = query.pregunta();
        if (pregunta == null || pregunta.isBlank() || pregunta.length() > 2000) {
            throw new DatoInvalidoException("Escribe una pregunta de entre 1 y 2000 caracteres.");
        }
        if (TenantContext.getNegocioActual() == null) {
            throw new AccesoNoAutorizadoException("Selecciona un negocio activo para consultar al asistente.");
        }
        String contexto = "Fecha de consulta: " + LocalDateTime.now() + "\n"
                + contextoEmpresarial.construir(TenantContext.getNegocioActual()) + "\n"
                + responderVentas() + "\n" + construirContextoNegocio()
                + "\nSe muestran como máximo 100 alertas de cada tipo. La ausencia de alertas no garantiza stock de todos los productos.";
        return geminiClient.responder(pregunta.trim(), contexto);
    }

    private String responderVentas() {
        Long idNegocio = TenantContext.getNegocioActual();
        if (idNegocio == null) {
            throw new AccesoNoAutorizadoException("No se especificó un negocio activo (header X-Id-Negocio)");
        }
        LocalDateTime ahora = LocalDateTime.now();
        List<Venta> actual = ventaRepository.findEntreFechas(idNegocio, ahora.minusDays(7), ahora);
        List<Venta> anterior = ventaRepository.findEntreFechas(idNegocio, ahora.minusDays(14), ahora.minusDays(7));
        BigDecimal totalActual = sumar(actual);
        BigDecimal totalAnterior = sumar(anterior);

        StringBuilder r = new StringBuilder(String.format(Locale.ROOT,
                "En los últimos 7 días registraste %d ventas por S/ %.2f.", actual.size(), totalActual));
        if (totalAnterior.signum() > 0) {
            double variacion = totalActual.subtract(totalAnterior).doubleValue() / totalAnterior.doubleValue() * 100;
            r.append(String.format(Locale.ROOT, " La semana anterior fueron %d ventas por S/ %.2f, es decir, %s %.0f %%.",
                    anterior.size(), totalAnterior, variacion >= 0 ? "un aumento de" : "una disminución de", Math.abs(variacion)));
        }
        return r.toString();
    }

    private BigDecimal sumar(List<Venta> ventas) {
        return ventas.stream().map(Venta::getTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
