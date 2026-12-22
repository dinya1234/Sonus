package sonus.project.controller;

import sonus.project.dto.user.BooleanFlagRequest;
import sonus.project.dto.user.CreateUserRequest;
import sonus.project.dto.user.UserResponse;
import sonus.project.security.CurrentUserService;
import sonus.project.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/users")
public class AdminUserController {

    private final UserService userService;
    private final CurrentUserService currentUserService;

    public AdminUserController(UserService userService, CurrentUserService currentUserService) {
        this.userService = userService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public List<UserResponse> listUsers() {
        return userService.listUsers(currentUserService.requireUserId());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse createUser(@Valid @RequestBody CreateUserRequest request) {
        return userService.createUser(currentUserService.requireUserId(), request);
    }

    @PutMapping("/{userId}/manager")
    public UserResponse setManager(
            @PathVariable UUID userId,
            @Valid @RequestBody BooleanFlagRequest request
    ) {
        return userService.setManager(
                currentUserService.requireUserId(),
                userId,
                request.value()
        );
    }

    @PutMapping("/{userId}/block")
    public UserResponse setBlocked(
            @PathVariable UUID userId,
            @Valid @RequestBody BooleanFlagRequest request
    ) {
        return userService.setBlocked(
                currentUserService.requireUserId(),
                userId,
                request.value()
        );
    }

    @DeleteMapping("/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteUser(@PathVariable UUID userId) {
        userService.deleteUser(currentUserService.requireUserId(), userId);
    }
}
