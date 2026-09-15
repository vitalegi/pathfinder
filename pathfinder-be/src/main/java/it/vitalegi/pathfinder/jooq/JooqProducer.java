package it.vitalegi.pathfinder.jooq;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Inject;
import org.jooq.DSLContext;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.jooq.impl.DefaultConfiguration;

import javax.sql.DataSource;

@ApplicationScoped
public class JooqProducer {

    @Inject
    DataSource dataSource;

    @Produces
    @ApplicationScoped
    public DSLContext dslContext() {
        DefaultConfiguration configuration = new DefaultConfiguration();
        configuration.set(dataSource);
        configuration.set(SQLDialect.POSTGRES);

        configuration.settings().setExecuteLogging(false);

        return DSL.using(configuration);
    }
}