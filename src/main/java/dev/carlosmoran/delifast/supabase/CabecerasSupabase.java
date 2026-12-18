package dev.carlosmoran.delifast.supabase;

import org.springframework.web.client.RestClient;

/**
 * Cabeceras de autenticación con la clave de servidor de Supabase.
 *
 * <p>La clave secreta nueva ({@code sb_secret_...}) no es un JWT: va solo en {@code apikey} y la
 * pasarela de Supabase pone el JWT de service_role. La clave {@code service_role} antigua (JWT)
 * va además en {@code Authorization: Bearer}, como hasta ahora.
 */
final class CabecerasSupabase {

    private CabecerasSupabase() {
    }

    static RestClient.Builder conClaveDeServidor(RestClient.Builder builder, String clave) {
        builder.defaultHeader("apikey", clave);
        if (clave != null && !clave.startsWith("sb_")) {
            builder.defaultHeader("Authorization", "Bearer " + clave);
        }
        return builder;
    }
}
