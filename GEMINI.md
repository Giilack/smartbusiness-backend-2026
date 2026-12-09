# Asistente con Gemini

El endpoint autenticado `POST /api/ia/asistente` recibe `{"pregunta":"¿Cómo van mis ventas?"}` y devuelve `{"respuesta":"..."}`. Usa el negocio activo del usuario (header `X-Id-Negocio`) y envía a Gemini un resumen de ventas de los últimos 7 días y los 7 anteriores, y hasta 100 alertas de stock y de demanda. Además envía rubro y tamaño, categorías del catálogo activo, hasta 100 productos con precios actuales de compra/venta y stock, e ingresos y unidades por producto de los últimos 30 días. No envía dirección, identificadores de clientes ni empleados. Prioriza los productos con mayores ingresos; el catálogo puede estar truncado. El margen calculado corresponde a precios actuales y no representa utilidad neta ni costos históricos. No envía usuarios, contraseñas ni detalles individuales de ventas. Cada pregunta es independiente; no se conserva historial en el proveedor desde la aplicación.

## Configuración en Windows PowerShell

1. Crea tu clave en [Google AI Studio](https://aistudio.google.com/api-keys).
2. En la terminal donde iniciarás el backend, configura la variable sin guardar la clave en archivos del repositorio:

```powershell
$claveGemini = Read-Host 'API key de Gemini' -AsSecureString
$env:GEMINI_API_KEY = [System.Net.NetworkCredential]::new('', $claveGemini).Password
$env:GEMINI_MODEL = 'gemini-2.5-flash'
.\mvnw.cmd spring-boot:run
```

También se carga el archivo local `.env.properties` del backend, ignorado por Git. Puede contener `app.gemini.api-key` y `app.gemini.model`. Inicia el servicio desde la carpeta del backend o desde la raíz de SMARTBUSINESS para cargarlo. Las propiedades de ese archivo tienen prioridad sobre los valores del archivo principal.

En producción configura `GEMINI_API_KEY` en las variables o secretos del servicio del backend y reinicia el servicio. Nunca la pongas en Angular ni en `environment.ts`. Los archivos `.env` comunes no se cargan automáticamente.

El modelo es configurable mediante `GEMINI_MODEL`; el valor predeterminado es `gemini-2.5-flash`. Verifica que esté disponible para tu proyecto. Google ofrece una [capa gratuita con límites](https://ai.google.dev/gemini-api/docs/pricing); generar una clave no garantiza uso ilimitado ni acceso gratuito a todos los modelos. En la capa gratuita, Google puede usar el contenido enviado para mejorar sus productos: considera esto antes de enviar datos del negocio.

## Verificación

Con la base de datos y ambos servicios activos, inicia sesión, selecciona un negocio y abre **Asistente IA**. Pregunta por las ventas o productos que requieren reposición. Si falta la clave, se excede la cuota o falla el proveedor, se muestra un mensaje explicativo; no se simula una respuesta con reglas.

Pruebas del cliente HTTP, sin consumir cuota ni requerir base de datos:

```powershell
.\mvnw.cmd '-Dtest=GeminiClientTest' test
```

La integración limita las preguntas a 2000 caracteres y la salida a 2048 tokens. Usa conexión de hasta 5 segundos y espera de respuesta de hasta 45 segundos, sin reintentos automáticos. Las respuestas son texto y no ejecutan operaciones en el sistema.

## Recomendaciones empresariales

El asistente combina indicadores de la base de datos con conocimiento empresarial general. Diferencia registros, hipótesis y propuestas; puede sugerir surtido inicial aunque no existan ventas. Recomienda pruebas pequeñas con métricas de seguimiento. No consulta tendencias actuales de internet ni ejecuta SQL generado por IA o cambios en registros.
