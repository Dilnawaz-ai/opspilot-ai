package com.opspilot.notification;

import com.opspilot.incident.Incident;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    public void notifyIncidentOpened(Incident incident, String serviceName) {
        log.info("[ALERT] {} | {} | service={} | severity={}",
                incident.getIncidentKey(), incident.getTitle(), serviceName, incident.getSeverity());
    }
}
