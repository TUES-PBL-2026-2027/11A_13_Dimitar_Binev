package bg.tues.vulntrack.finding;

import java.util.Arrays;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.boot.context.properties.source.InvalidConfigurationPropertyValueException;
import org.springframework.context.EnvironmentAware;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Stops the startup with a clear message if the setting risk.strategy has an unknown value. Otherwise no
 * strategy would be created, and the error would only say that FindingService misses one.
 */
@Component
public class RiskStrategyCheck implements BeanFactoryPostProcessor, EnvironmentAware {

    private static final String SETTING = "risk.strategy";

    private Environment environment;

    @Override
    public void setEnvironment(Environment environment) {
        this.environment = environment;
    }

    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) {
        String value = environment.getProperty(SETTING);
        if (value != null
                && Arrays.stream(RiskStrategyType.values()).noneMatch(type -> type.name().equalsIgnoreCase(value))) {
            String allowed = Arrays.toString(RiskStrategyType.values());
            throw new InvalidConfigurationPropertyValueException(
                    SETTING, value, "Настройката RISK_STRATEGY трябва да е една от " + allowed + ".");
        }
    }
}
