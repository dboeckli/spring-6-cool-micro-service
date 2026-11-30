package ch.dboeckli.springframeworkguru.spring6coolmicroservice.config;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;

import static org.assertj.core.api.Assertions.assertThat;

class KafkaConfigTest {

    @Test
    void hasPrivateConstructor() throws Exception {
        Constructor<KafkaConfig> constructor = KafkaConfig.class.getDeclaredConstructor();

        assertThat(Modifier.isPrivate(constructor.getModifiers())).isTrue();

        constructor.setAccessible(true);
        assertThat(constructor.newInstance()).isNotNull();
    }

}
