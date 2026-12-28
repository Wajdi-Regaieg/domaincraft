package com.domaincraft.application;

import com.domaincraft.domain.event.ContextModelEvent;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Audit log: reacts to the domain events (Spring Events). */
@Component
class EventLogger {
    @EventListener
    void on(ContextModelEvent event) {
        LoggerFactory.getLogger(getClass()).info("Domain event: {}", event);
    }
}
