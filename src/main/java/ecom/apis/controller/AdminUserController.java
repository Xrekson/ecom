package ecom.apis.controller;

import ecom.apis.DTO.ChangeRoleRequest;
import ecom.apis.security.CurrentUserService;
import ecom.apis.service.AdminUserService;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/users")
public class AdminUserController {
    private final AdminUserService adminUserService;
    private final CurrentUserService currentUserService;

    public AdminUserController(AdminUserService adminUserService, CurrentUserService currentUserService) {
        this.adminUserService = adminUserService;
        this.currentUserService = currentUserService;
    }

    @PatchMapping("/{userId}/role")
    public Map<String, Object> changeRole(
        Authentication authentication,
        @PathVariable long userId,
        @Valid @RequestBody ChangeRoleRequest request
    ) {
        currentUserService.requireRole(authentication, "ADMIN");
        return adminUserService.changeRole(userId, request.roleCode());
    }
}
