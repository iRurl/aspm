package com.vuln.platform.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "adapter_script")
public class AdapterScript {
   @Id
   @GeneratedValue(strategy = GenerationType.IDENTITY)
   private Long id;

   @Column(nullable = false, unique = true, length = 64)
   private String code;

   @Column(nullable = false, length = 128)
   private String name;

   @Column(nullable = false, length = 16)
   private String language = "python";

   @Column(columnDefinition = "text")
   private String description;

   @Column(nullable = false, columnDefinition = "text")
   private String content;

   @Column(name = "built_in", nullable = false)
   private Boolean builtIn = false;

   @Column(name = "created_at", nullable = false)
   private OffsetDateTime createdAt;

   @Column(name = "updated_at", nullable = false)
   private OffsetDateTime updatedAt;

   public Long getId() { return id; }
   public void setId(Long id) { this.id = id; }
   public String getCode() { return code; }
   public void setCode(String code) { this.code = code; }
   public String getName() { return name; }
   public void setName(String name) { this.name = name; }
   public String getLanguage() { return language; }
   public void setLanguage(String language) { this.language = language; }
   public String getDescription() { return description; }
   public void setDescription(String description) { this.description = description; }
   public String getContent() { return content; }
   public void setContent(String content) { this.content = content; }
   public Boolean getBuiltIn() { return builtIn; }
   public void setBuiltIn(Boolean builtIn) { this.builtIn = builtIn; }
   public OffsetDateTime getCreatedAt() { return createdAt; }
   public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
   public OffsetDateTime getUpdatedAt() { return updatedAt; }
   public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
