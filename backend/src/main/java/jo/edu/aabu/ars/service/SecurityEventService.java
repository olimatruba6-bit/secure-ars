package jo.edu.aabu.ars.service;

import jo.edu.aabu.ars.repo.EventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Writes SECURITY_EVENTS. Uses its own transaction so a denial is still recorded when the
 * request's main transaction is rolled back.
 */
@Service
public class SecurityEventService {
    private static final Logger LOG = LoggerFactory.getLogger(SecurityEventService.class);
    private final EventRepository events;

    public SecurityEventService(EventRepository events) { this.events = events; }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void log(String actor, String type, String outcome, String ip, String details) {
        try {
            events.insert(actor, type, outcome, ip, details);
        } catch (RuntimeException e) {
            // never let logging break the request, but never lose the fact either
            LOG.error("Could not write security event {} {} for {}", type, outcome, actor, e);
        }
    }
}
