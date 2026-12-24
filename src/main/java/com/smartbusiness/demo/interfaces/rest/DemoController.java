package com.smartbusiness.demo.interfaces.rest;

import com.smartbusiness.demo.application.DemoService;
import com.smartbusiness.usuario.interfaces.rest.resources.LoginResponse;
import com.smartbusiness.usuario.interfaces.rest.transform.LoginResponseFromSesionAssembler;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/** Entrada sin registro. Solo existe con el perfil «demo»; en producción responde 404. */
@RestController
@Profile("demo")
public class DemoController {

    private final DemoService demoService;

    public DemoController(DemoService demoService) {
        this.demoService = demoService;
    }

    @PostMapping("/api/auth/demo")
    public ResponseEntity<LoginResponse> entrar() {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(LoginResponseFromSesionAssembler.toResponse(demoService.crearVisitante()));
    }
}
