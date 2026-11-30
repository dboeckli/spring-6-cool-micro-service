package ch.dboeckli.springframeworkguru.spring6coolmicroservice.services;

import ch.guru.springframework.spring6restmvcapi.events.DrinkRequestEvent;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DrinkRequestProcessorImplTest {

    private final DrinkRequestProcessorImpl drinkRequestProcessor = new DrinkRequestProcessorImpl();

    @Test
    void processDrinkRequestIgnoresInterruptAfterReinterruptingThread() {
        Thread.currentThread().interrupt();
        try {
            drinkRequestProcessor.processDrinkRequest(DrinkRequestEvent.builder().build());

            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        }
        finally {
            Thread.interrupted();
        }
    }

}
