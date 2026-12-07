# Votaciones · Frontend en React

Interfaz para la `voting-api` (Spring Boot + JWT). React 18, Vite y React Router.

## Cómo correrlo

1. Levanta la API (puerto 8080), como siempre: `mvn spring-boot:run`.
2. En esta carpeta:

```bash
npm install
npm run dev
```

3. Abre http://localhost:5173

En desarrollo, Vite reenvía `/api/*` a `http://localhost:8080/*`, así que **no necesitas tocar el backend ni configurar CORS**.

Admin por defecto (lo crea `DataInitializer`): `admin@votaciones.com` / `admin123`

## Pantallas

| Ruta | Quién | Qué hace |
|---|---|---|
| `/` | Público | Resultados por elección con barras, participación y refresco cada 15 s |
| `/votar` | VOTER | Tarjetón, confirmación y sello de "Voto registrado" |
| `/login`, `/registro` | Público | Autenticación con JWT (se guarda en localStorage) |
| `/admin` | ADMIN | Crear y eliminar elecciones, partidos, candidatos y votantes; auditar votos |

## Producción (si el front y la API están en dominios distintos)

Crea `.env` con `VITE_API_URL=https://tu-api...` y agrega CORS al backend. En `SecurityConfig.java`:

```java
// dentro de securityFilterChain, junto a .csrf(...)
.cors(Customizer.withDefaults())

// y este bean en la misma clase
@Bean
public CorsConfigurationSource corsConfigurationSource() {
    CorsConfiguration cfg = new CorsConfiguration();
    cfg.setAllowedOrigins(List.of("https://tu-frontend.com", "http://localhost:5173"));
    cfg.setAllowedMethods(List.of("GET", "POST", "DELETE", "OPTIONS"));
    cfg.setAllowedHeaders(List.of("Authorization", "Content-Type"));
    UrlBasedCorsConfigurationSource src = new UrlBasedCorsConfigurationSource();
    src.registerCorsConfiguration("/**", cfg);
    return src;
}
```

Luego `npm run build` y sube la carpeta `dist/`.

## Estructura

```
src/
  api.js          cliente HTTP (token, errores, endpoints)
  auth.jsx        sesión y roles
  hooks.js        useAsync, colores por partido, fechas
  pages/          Home, Vote, Login, Register, Admin
  components/     Header, ui (errores, carga, estados vacíos)
  styles.css      todo el diseño
```
