package com.example.enterprise_ai_backend.event;

/**
 * Spring application event published whenever an admin mutates a user's state.
 */
public class UserManagementEvent {

    private final String actorEmail;
    private final String targetUserId;
    private final String action;
    private final String details;

    public UserManagementEvent(String actorEmail, String targetUserId, String action, String details) {
        this.actorEmail = actorEmail;
        this.targetUserId = targetUserId;
        this.action = action;
        this.details = details;
    }

    public String getActorEmail() { return actorEmail; }
    public String getTargetUserId() { return targetUserId; }
    public String getAction() { return action; }
    public String getDetails() { return details; }
}
