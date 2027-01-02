package fr.tiogars.domaintemplate.settings.mcp;

import org.springframework.data.jpa.repository.JpaRepository;

interface McpAccessRepository extends JpaRepository<McpAccessEntity, Integer> {
}
