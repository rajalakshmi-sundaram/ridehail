package com.gocomet.ridehail.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class NotificationService {
    
    private final SimpMessagingTemplate messagingTemplate;
    
    public NotificationService(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }
    
    public void notifyRider(Long riderId, String message) {
        try {
            messagingTemplate.convertAndSend("/topic/rider/" + riderId, message);
            log.info("Notification sent to rider {}: {}", riderId, message);
        } catch (Exception e) {
            log.error("Failed to notify rider: {}", riderId, e);
        }
    }
    
    public void notifyDriver(Long driverId, String message) {
        try {
            messagingTemplate.convertAndSend("/topic/driver/" + driverId, message);
            log.info("Notification sent to driver {}: {}", driverId, message);
        } catch (Exception e) {
            log.error("Failed to notify driver: {}", driverId, e);
        }
    }
    
    public void broadcastTripUpdate(Long tripId, Object tripData) {
        try {
            messagingTemplate.convertAndSend("/topic/trip/" + tripId, tripData);
        } catch (Exception e) {
            log.error("Failed to broadcast trip update: {}", tripId, e);
        }
    }
}