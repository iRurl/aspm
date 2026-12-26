package com.vuln.platform.domain;

import com.vuln.platform.util.BizNos;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.List;
import lombok.Generated;
import org.hibernate.annotations.JdbcTypeCode;

@Entity
@Table(
   name = "scan_task"
)
public class ScanTask {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "task_no",
      nullable = false,
      length = 32,
      unique = true
   )
   private String taskNo;
   @Column(
      nullable = false
   )
   private String name;
   @Column(
      name = "tool_instance_id",
      length = 64
   )
   private String toolInstanceId;
   @Column(
      nullable = false,
      length = 32
   )
   private String status;
   @Column(
      name = "error_message",
      columnDefinition = "TEXT"
   )
   private String errorMessage;
   @Column(
      name = "created_by"
   )
   private Long createdBy;
   @Column(
      name = "last_handled_by"
   )
   private Long lastHandledBy;
   @Column(
      name = "last_handled_at"
   )
   private OffsetDateTime lastHandledAt;
   @Column(
      name = "project_asset_id"
   )
   private Long projectAssetId;
   @Column(
      name = "app_system_id"
   )
   private Long appSystemId;
   @Column(
      name = "app_subsystem_id"
   )
   private Long appSubsystemId;
   @Column(
      name = "app_system_version_id"
   )
   private Long appSystemVersionId;
   @Column(
      name = "app_system_version",
      length = 64
   )
   private String appSystemVersion;
   @Column(
      name = "app_subsystem_version_id"
   )
   private Long appSubsystemVersionId;
   @Column(
      name = "app_subsystem_version",
      length = 64
   )
   private String appSubsystemVersion;
   @Column(
      name = "repo_type",
      length = 16
   )
   private String repoType;
   @Column(
      name = "repo_url",
      length = 1024
   )
   private String repoUrl;
   @Column(
      name = "repo_branch",
      length = 256
   )
   private String repoBranch;
   @Column(
      name = "repo_username",
      length = 256
   )
   private String repoUsername;
   @Column(
      name = "repo_password",
      length = 512
   )
   private String repoPassword;
   @Column(
      name = "sonar_project_key",
      length = 256
   )
   private String sonarProjectKey;
   @Column(
      name = "scan_phase",
      length = 32
   )
   private String scanPhase;
   @Column(
      name = "workspace_path",
      length = 1024
   )
   private String workspacePath;
   @Column(
      name = "started_at"
   )
   private OffsetDateTime startedAt;
   @Column(
      name = "finished_at"
   )
   private OffsetDateTime finishedAt;
   @Column(
      name = "gate_result",
      length = 16
   )
   private String gateResult;
   @Column(
      name = "gate_policy_id"
   )
   private Long gatePolicyId;
   @JdbcTypeCode(3001)
   @Column(
      name = "gate_policy_ids",
      columnDefinition = "jsonb"
   )
   private List<Long> gatePolicyIds;
   @Column(
      name = "gate_reason",
      length = 2048
   )
   private String gateReason;
   @Column(
      name = "gate_hit_count"
   )
   private Integer gateHitCount;
   @Column(
      name = "gate_evaluated_at"
   )
   private OffsetDateTime gateEvaluatedAt;
   @Column(
      name = "created_at",
      nullable = false
   )
   private OffsetDateTime createdAt;

   public void markHandledBy(Long userId) {
      if (userId != null) {
         this.lastHandledBy = userId;
         this.lastHandledAt = OffsetDateTime.now();
      }
   }

   @PostPersist
   void assignTaskNo() {
      if ((this.taskNo == null || this.taskNo.isBlank()) && this.id != null) {
         this.taskNo = BizNos.taskNo(this.id, this.createdAt);
      }
   }

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public String getTaskNo() {
      return this.taskNo;
   }

   @Generated
   public String getName() {
      return this.name;
   }

   @Generated
   public String getToolInstanceId() {
      return this.toolInstanceId;
   }

   @Generated
   public String getStatus() {
      return this.status;
   }

   @Generated
   public String getErrorMessage() {
      return this.errorMessage;
   }

   @Generated
   public Long getCreatedBy() {
      return this.createdBy;
   }

   @Generated
   public Long getLastHandledBy() {
      return this.lastHandledBy;
   }

   @Generated
   public OffsetDateTime getLastHandledAt() {
      return this.lastHandledAt;
   }

   @Generated
   public Long getProjectAssetId() {
      return this.projectAssetId;
   }

   @Generated
   public Long getAppSystemId() {
      return this.appSystemId;
   }

   @Generated
   public Long getAppSubsystemId() {
      return this.appSubsystemId;
   }

   @Generated
   public Long getAppSystemVersionId() {
      return this.appSystemVersionId;
   }

   @Generated
   public String getAppSystemVersion() {
      return this.appSystemVersion;
   }

   @Generated
   public Long getAppSubsystemVersionId() {
      return this.appSubsystemVersionId;
   }

   @Generated
   public String getAppSubsystemVersion() {
      return this.appSubsystemVersion;
   }

   @Generated
   public String getRepoType() {
      return this.repoType;
   }

   @Generated
   public String getRepoUrl() {
      return this.repoUrl;
   }

   @Generated
   public String getRepoBranch() {
      return this.repoBranch;
   }

   @Generated
   public String getRepoUsername() {
      return this.repoUsername;
   }

   @Generated
   public String getRepoPassword() {
      return this.repoPassword;
   }

   @Generated
   public String getSonarProjectKey() {
      return this.sonarProjectKey;
   }

   @Generated
   public String getScanPhase() {
      return this.scanPhase;
   }

   @Generated
   public String getWorkspacePath() {
      return this.workspacePath;
   }

   @Generated
   public OffsetDateTime getStartedAt() {
      return this.startedAt;
   }

   @Generated
   public OffsetDateTime getFinishedAt() {
      return this.finishedAt;
   }

   @Generated
   public String getGateResult() {
      return this.gateResult;
   }

   @Generated
   public Long getGatePolicyId() {
      return this.gatePolicyId;
   }

   @Generated
   public List<Long> getGatePolicyIds() {
      return this.gatePolicyIds;
   }

   @Generated
   public String getGateReason() {
      return this.gateReason;
   }

   @Generated
   public Integer getGateHitCount() {
      return this.gateHitCount;
   }

   @Generated
   public OffsetDateTime getGateEvaluatedAt() {
      return this.gateEvaluatedAt;
   }

   @Generated
   public OffsetDateTime getCreatedAt() {
      return this.createdAt;
   }

   @Generated
   public void setId(final Long id) {
      this.id = id;
   }

   @Generated
   public void setTaskNo(final String taskNo) {
      this.taskNo = taskNo;
   }

   @Generated
   public void setName(final String name) {
      this.name = name;
   }

   @Generated
   public void setToolInstanceId(final String toolInstanceId) {
      this.toolInstanceId = toolInstanceId;
   }

   @Generated
   public void setStatus(final String status) {
      this.status = status;
   }

   @Generated
   public void setErrorMessage(final String errorMessage) {
      this.errorMessage = errorMessage;
   }

   @Generated
   public void setCreatedBy(final Long createdBy) {
      this.createdBy = createdBy;
   }

   @Generated
   public void setLastHandledBy(final Long lastHandledBy) {
      this.lastHandledBy = lastHandledBy;
   }

   @Generated
   public void setLastHandledAt(final OffsetDateTime lastHandledAt) {
      this.lastHandledAt = lastHandledAt;
   }

   @Generated
   public void setProjectAssetId(final Long projectAssetId) {
      this.projectAssetId = projectAssetId;
   }

   @Generated
   public void setAppSystemId(final Long appSystemId) {
      this.appSystemId = appSystemId;
   }

   @Generated
   public void setAppSubsystemId(final Long appSubsystemId) {
      this.appSubsystemId = appSubsystemId;
   }

   @Generated
   public void setAppSystemVersionId(final Long appSystemVersionId) {
      this.appSystemVersionId = appSystemVersionId;
   }

   @Generated
   public void setAppSystemVersion(final String appSystemVersion) {
      this.appSystemVersion = appSystemVersion;
   }

   @Generated
   public void setAppSubsystemVersionId(final Long appSubsystemVersionId) {
      this.appSubsystemVersionId = appSubsystemVersionId;
   }

   @Generated
   public void setAppSubsystemVersion(final String appSubsystemVersion) {
      this.appSubsystemVersion = appSubsystemVersion;
   }

   @Generated
   public void setRepoType(final String repoType) {
      this.repoType = repoType;
   }

   @Generated
   public void setRepoUrl(final String repoUrl) {
      this.repoUrl = repoUrl;
   }

   @Generated
   public void setRepoBranch(final String repoBranch) {
      this.repoBranch = repoBranch;
   }

   @Generated
   public void setRepoUsername(final String repoUsername) {
      this.repoUsername = repoUsername;
   }

   @Generated
   public void setRepoPassword(final String repoPassword) {
      this.repoPassword = repoPassword;
   }

   @Generated
   public void setSonarProjectKey(final String sonarProjectKey) {
      this.sonarProjectKey = sonarProjectKey;
   }

   @Generated
   public void setScanPhase(final String scanPhase) {
      this.scanPhase = scanPhase;
   }

   @Generated
   public void setWorkspacePath(final String workspacePath) {
      this.workspacePath = workspacePath;
   }

   @Generated
   public void setStartedAt(final OffsetDateTime startedAt) {
      this.startedAt = startedAt;
   }

   @Generated
   public void setFinishedAt(final OffsetDateTime finishedAt) {
      this.finishedAt = finishedAt;
   }

   @Generated
   public void setGateResult(final String gateResult) {
      this.gateResult = gateResult;
   }

   @Generated
   public void setGatePolicyId(final Long gatePolicyId) {
      this.gatePolicyId = gatePolicyId;
   }

   @Generated
   public void setGatePolicyIds(final List<Long> gatePolicyIds) {
      this.gatePolicyIds = gatePolicyIds;
   }

   @Generated
   public void setGateReason(final String gateReason) {
      this.gateReason = gateReason;
   }

   @Generated
   public void setGateHitCount(final Integer gateHitCount) {
      this.gateHitCount = gateHitCount;
   }

   @Generated
   public void setGateEvaluatedAt(final OffsetDateTime gateEvaluatedAt) {
      this.gateEvaluatedAt = gateEvaluatedAt;
   }

   @Generated
   public void setCreatedAt(final OffsetDateTime createdAt) {
      this.createdAt = createdAt;
   }
}
