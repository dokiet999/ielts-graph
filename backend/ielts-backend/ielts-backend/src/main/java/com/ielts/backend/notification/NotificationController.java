package com.ielts.backend.notification;

import com.ielts.backend.common.BaseResponse;
import com.ielts.backend.constant.PaginationConstants;
import com.ielts.backend.notification.dto.MarkAllReadResponse;
import com.ielts.backend.notification.dto.NotificationResponse;
import com.ielts.backend.notification.dto.UnreadCountResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@Tag(name = "Notifications", description = "In-app notifications for signed-in students, teachers, and admins")
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping
    @Operation(summary = "List notifications of the current user, newest first")
    public BaseResponse<List<NotificationResponse>> list(
            @AuthenticationPrincipal UserDetails principal,
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(defaultValue = PaginationConstants.DEFAULT_PAGE_STR) int page,
            @RequestParam(defaultValue = PaginationConstants.DEFAULT_SIZE_STR) int size) {
        PageRequest pageable = PaginationConstants.of(
                page,
                size,
                Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id")));
        return BaseResponse.ofSuccess(notificationService.list(principal.getUsername(), unreadOnly, pageable));
    }

    @GetMapping("/unread-count")
    @Operation(summary = "Count unread notifications of the current user")
    public BaseResponse<UnreadCountResponse> unreadCount(@AuthenticationPrincipal UserDetails principal) {
        return BaseResponse.ofSuccess(notificationService.getUnreadCount(principal.getUsername()));
    }

    @PatchMapping("/{id}/read")
    @Operation(summary = "Mark one notification as read")
    public BaseResponse<NotificationResponse> markAsRead(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails principal) {
        return BaseResponse.ofSuccess(notificationService.markAsRead(id, principal.getUsername()));
    }

    @PatchMapping("/read-all")
    @Operation(summary = "Mark all unread notifications of the current user as read")
    public BaseResponse<MarkAllReadResponse> markAllAsRead(@AuthenticationPrincipal UserDetails principal) {
        return BaseResponse.ofSuccess(notificationService.markAllAsRead(principal.getUsername()));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete one notification owned by the current user")
    public BaseResponse<Void> delete(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails principal) {
        notificationService.delete(id, principal.getUsername());
        return BaseResponse.ofDeleteSuccess();
    }
}
