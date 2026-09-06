package it.vitalegi.pathfinder.mybatis;

import io.quarkus.runtime.StartupEvent;
import it.vitalegi.pathfinder.mybatis.typehandler.UuidTypeHandler;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import org.apache.ibatis.session.SqlSessionFactory;

import java.util.UUID;

@ApplicationScoped
public class MyBatisConfig {

    @Inject
    SqlSessionFactory sqlSessionFactory;

    void onStart(@Observes StartupEvent ev) {
        sqlSessionFactory.getConfiguration()
                .getTypeHandlerRegistry()
                .register(UUID.class, new UuidTypeHandler());
    }
}