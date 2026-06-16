package com.example.userauthservice.Controller;


import com.example.userauthservice.DTO.UserRequestDTO;
import com.example.userauthservice.DTO.UserResponseDTO;
import com.example.userauthservice.Model.User;
import com.example.userauthservice.Service.IUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/v1/user")
@Tag(name = "User Management", description = "APIs for managing users - Create, Read, Update, Delete operations")
public class UserController {

    private final IUserService userService;

    public UserController(IUserService userService) {
        this.userService = userService;
    }

    @PostMapping
    @Operation(summary = "Create a new user", description = "Creates a new user account. If user exists but is inactive, reactivates it.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "User created successfully",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = UserResponseDTO.class))),
            @ApiResponse(responseCode = "400", description = "Invalid input or validation error"),
            @ApiResponse(responseCode = "409", description = "User with this email already exists and is active")
    })
    public ResponseEntity<UserResponseDTO> createUser(@Valid @RequestBody UserRequestDTO request) {
        User created = userService.createUser(request);
        UserResponseDTO response = toResponse(created);
        URI location = URI.create(String.format("/v1/user/%d", created.getId()));
        return ResponseEntity.created(location).body(response);
    }

    @GetMapping
    @Operation(summary = "Get all users (non-paginated)", description = "Retrieves all active users in a simple list format. For large datasets, use /page endpoint instead.")
    @ApiResponse(responseCode = "200", description = "List of users retrieved successfully",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = UserResponseDTO.class)))
    public ResponseEntity<List<UserResponseDTO>> getAllUsers() {
        List<UserResponseDTO> list = userService.getAllUsers()
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(list);
    }

    @GetMapping("/pagination")
    @Operation(summary = "Get all users with pagination", description = "Retrieves users with pagination support. Use query parameters: page, size, sort")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Paginated list of users retrieved successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid pagination parameters")
    })
    public ResponseEntity<Page<UserResponseDTO>> getAllUsersPaginated(
            @Parameter(description = "Page number (0-indexed)", example = "0", required = false)
            @RequestParam(defaultValue = "0") int page,

            @Parameter(description = "Page size", example = "10", required = false)
            @RequestParam(defaultValue = "10") int size,

            @Parameter(description = "Sort by field (e.g., 'username,asc' or 'createdAt,desc')", example = "id,desc", required = false)
            @RequestParam(required = false) String sort) {

        Pageable pageable = createPageable(page, size, sort);
        Page<User> users = userService.getAllUsers(pageable);
        Page<UserResponseDTO> response = users.map(this::toResponse);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get user by ID", description = "Retrieves a specific user by their unique identifier.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "User found and retrieved successfully"),
            @ApiResponse(responseCode = "404", description = "User not found with the given ID")
    })
    public ResponseEntity<UserResponseDTO> getUser(
            @Parameter(description = "User ID", example = "1", required = true)
            @PathVariable Long id) {
        User user = userService.getUserById(id);
        return ResponseEntity.ok(toResponse(user));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update user", description = "Updates user information by ID. Passwords will be encrypted.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "User updated successfully"),
            @ApiResponse(responseCode = "404", description = "User not found"),
            @ApiResponse(responseCode = "400", description = "Invalid input or validation error")
    })
    public ResponseEntity<UserResponseDTO> updateUser(
            @Parameter(description = "User ID", example = "1", required = true)
            @PathVariable Long id,
            @Valid @RequestBody UserRequestDTO request) {
        User updated = userService.updateUser(id, request);
        return ResponseEntity.ok(toResponse(updated));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Soft delete user", description = "Marks user as inactive (soft delete). Data remains in database for recovery.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "User deleted successfully"),
            @ApiResponse(responseCode = "404", description = "User not found")
    })
    public ResponseEntity<Void> deleteUser(
            @Parameter(description = "User ID", example = "1", required = true)
            @PathVariable Long id) {
        userService.deleteUser(id);
        return ResponseEntity.noContent().build();
    }

    // Helper method to create Pageable from query params
    private Pageable createPageable(int page, int size, String sort) {
        if (sort == null || sort.isBlank()) {
            return PageRequest.of(page, size);
        }

        String[] sortParts = sort.split(",");
        String field = sortParts[0].trim();
        Sort.Direction direction = sortParts.length > 1 && sortParts[1].trim().equalsIgnoreCase("asc")
                ? Sort.Direction.ASC
                : Sort.Direction.DESC;

        return PageRequest.of(page, size, Sort.by(direction, field));
    }

    private UserResponseDTO toResponse(User u) {
        if (u == null) return null;
        UserResponseDTO dto = new UserResponseDTO();
        dto.setId(u.getId());
        dto.setUsername(u.getUsername());
        dto.setEmail(u.getEmail());
        return dto;
    }
}
