package it.vitalegi.pathfinder.util;

import io.quarkus.security.identity.SecurityIdentity;
import org.eclipse.microprofile.jwt.JsonWebToken;

public class JWTUtil {

    public static String getSub(SecurityIdentity identity) {
        var jwt = (JsonWebToken) identity.getPrincipal();
        if (jwt == null) {
            return null;
        }
        return jwt.getSubject();
    }
}
