package ecom.apis.controller;

import ecom.apis.security.CurrentUserService;
import ecom.apis.service.NotificationService;
import java.util.Map;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {
    private final NotificationService notificationService;
    private final CurrentUserService currentUserService;

    public NotificationController(NotificationService notificationService, CurrentUserService currentUserService) {
        this.notificationService = notificationService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public Map<String, Object> list(
        Authentication authentication,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return notificationService.list(currentUserService.id(authentication), page, size);
    }

    @PatchMapping("/{id}/read")
    public Map<String, Object> markRead(Authentication authentication, @PathVariable long id) {
        return notificationService.markRead(currentUserService.id(authentication), id);
    }

    @PatchMapping("/read-all")
    public Map<String, Object> markAllRead(Authentication authentication) {
        return notificationService.markAllRead(currentUserService.id(authentication));
    }
}
