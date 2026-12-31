package com.example.enterprise_ai_backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;

import java.util.List;

/**
 * Request payload for performing bulk actions on multiple users.
 */
public class BulkUserActionRequest {

    @NotEmpty(message = "At least one user ID must be selected")
    private List<String> userIds;

    @NotBlank(message = "Action is required")
    @Pattern(
        regexp = "^(PROMOTE|DEMOTE|BLOCK|UNBLOCK|DELETE)$",
        message = "Action must be one of PROMOTE, DEMOTE, BLOCK, UNBLOCK, DELETE"
    )
    private String action;

    public List<String> getUserIds() { return userIds; }
    public void setUserIds(List<String> userIds) { this.userIds = userIds; }

    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
}
