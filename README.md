# SmartBusiness IA: backend

API REST para que bodegas, ferreterías y farmacias controlen productos, inventario y ventas.
Hecha con Java 17, Spring Boot 3, Spring Security (JWT) y MySQL. La estructura está explicada
en [ARQUITECTURA.md](ARQUITECTURA.md).

Es un proyecto universitario en equipo. Esta copia parte del
[repositorio original](https://github.com/JeremyVera2005/smartbusiness-backend-2026) y conserva
el historial y la autoría de cada integrante. El frontend está en
[smartbusiness-frontend-2026](https://github.com/Giilack/smartbusiness-frontend-2026).

## Ramas

- `main`: la versión del equipo, con MySQL.
- `demo`: agrega una demostración sin registro, con datos ficticios.

## Probar la demostración

Necesita Java 17 o superior. No hace falta instalar una base de datos.

```bash
export JWT_SECRET="una-clave-local-de-al-menos-32-caracteres"
export SPRING_PROFILES_ACTIVE=demo
./mvnw spring-boot:run
```

`POST /api/auth/demo` crea un visitante con su propia bodega y ferretería de ejemplo. Los datos
viven en memoria (H2): se borran al reiniciar el servidor y solo se guardan los 40 visitantes más
recientes. Con el perfil de producción esa ruta no existe.

## Ejecutar con MySQL

Crea la base con `database/schema.sql` y define `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`,
`DB_PASSWORD` y `JWT_SECRET`. `GEMINI_API_KEY` es opcional y activa el asistente Sabi.
