package bg.tues.vulntrack.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.transaction.support.TransactionTemplate;

@Configuration
public class SessionConfig {

    /**
     * Spring Session finds this bean by its name. By default it opens a transaction of its own, which needs a
     * second connection when a service deletes sessions. With many such requests at once, all connections would
     * be held by requests waiting for a second one. This one joins the transaction of the service, so the
     * sessions also disappear together with the change or not at all.
     */
    @Bean
    public TransactionOperations springSessionTransactionOperations(PlatformTransactionManager transactionManager) {
        return new TransactionTemplate(transactionManager);
    }
}
