package jo.edu.aabu.ars.config;

import javax.sql.DataSource;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Wraps the pooled DataSource so every connection carries the current user's identity (see IdentityDataSource). */
@Configuration
public class DataSourceConfig {
    @Bean
    static BeanPostProcessor identityDataSourcePostProcessor() {
        return new BeanPostProcessor() {
            @Override
            public Object postProcessAfterInitialization(Object bean, String beanName) {
                if (bean instanceof DataSource ds && !(bean instanceof IdentityDataSource)) {
                    return new IdentityDataSource(ds);
                }
                return bean;
            }
        };
    }
}
