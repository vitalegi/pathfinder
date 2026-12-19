package it.vitalegi.pathfinder.auth;

import io.quarkus.security.Authenticated;
import it.vitalegi.pathfinder.auth.rbac.Authorization;
import it.vitalegi.pathfinder.auth.rbac.Permission;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.jwt.JsonWebToken;

import java.util.List;

/** Sessione corrente: `sub` e permessi dell'utente, per mostrare o nascondere i comandi nel frontend. */
@Path("/session")
@Authenticated
@Produces(MediaType.APPLICATION_JSON)
public class SessionResource {

    public record SessionDto(String sub, List<Permission> permissions) {
    }

    @Inject
    JsonWebToken jwt;

    @Inject
    Authorization authorization;

    @GET
    public SessionDto get() {
        return new SessionDto(jwt.getSubject(), authorization.permissions().stream().sorted().toList());
    }
}
