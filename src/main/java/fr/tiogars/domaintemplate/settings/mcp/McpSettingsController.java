package fr.tiogars.domaintemplate.settings.mcp;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1/settings/mcp")
@Tag(name = "MCP settings")
@SecurityRequirement(name = "bearerAuth")
public class McpSettingsController {

    private final McpAccessService access;
    private final String endpoint;

    McpSettingsController(McpAccessService access, @Value("${spring.ai.mcp.server.streamable-http.mcp-endpoint}") String endpoint) {
        this.access = access;
        this.endpoint = endpoint;
    }

    @GetMapping
    @Operation(summary = "Read MCP access status")
    ResponseEntity<McpStatus> status() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new McpStatus(access.isActive(), endpoint));
    }

    @PostMapping
    @Operation(summary = "Activate MCP access or rotate the existing token")
    ResponseEntity<McpToken> rotateToken() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new McpToken(access.rotate()));
    }

    @DeleteMapping
    @Operation(summary = "Revoke the MCP access token")
    ResponseEntity<Void> revokeToken() {
        access.revoke();
        return ResponseEntity.noContent().build();
    }

    record McpStatus(boolean active, String endpoint) {
    }

    record McpToken(String token) {
        @Override
        public String toString() {
            return "McpToken[redacted]";
        }
    }
}
