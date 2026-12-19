package it.vitalegi.pathfinder.auth.rbac;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithParentName;

import java.util.List;
import java.util.Map;

/**
 * Permessi di ogni gruppo Cognito, es. {@code pathfinder.rbac.PATHFINDER_USER=VIEW_MEDIA,DOWNLOAD_MEDIA}. Il gruppo
 * {@link Authorization#ADMIN_GROUP} ha sempre tutti i permessi, senza bisogno di elencarli; chi non è in un gruppo
 * configurato non ha permessi.
 */
@ConfigMapping(prefix = "pathfinder.rbac")
public interface RbacConfig {

    @WithParentName
    Map<String, List<Permission>> rbac();
}
