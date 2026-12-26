import http from './http.js';
import { downloadXlsxTemplate } from '../utils/download.js';

// ---------- 项目资产 ----------
/** 获取项目资产列表 -> 数组 */
export function fetchProjects() {
  return http.get('/assets/projects');
}

/** 新建项目资产 -> 项目对象 */
export function createProject(payload) {
  return http.post('/assets/projects', payload);
}

/** 更新项目资产 -> 项目对象 */
export function updateProject(id, payload) {
  return http.put(`/assets/projects/${id}`, payload);
}

// ---------- 应用系统 / 系统模块 ----------
/** 获取应用系统列表 -> 数组 */
export function fetchAppSystems() {
  return http.get('/assets/app-systems');
}

/** 新建应用系统 -> 应用系统对象 */
export function createAppSystem(payload) {
  return http.post('/assets/app-systems', payload);
}

/** 更新应用系统 -> 应用系统对象 */
export function updateAppSystem(id, payload) {
  return http.put(`/assets/app-systems/${id}`, payload);
}

/** 获取系统模块（子系统）列表 -> 数组 */
export function fetchAppSubsystems() {
  return http.get('/assets/app-subsystems');
}

/** 获取字段目录/来源类型配置 -> { coreFields, fields, ... }（注意不是纯数组） */
export function fetchSourceTypes() {
  return http.get('/source-types');
}

/** 新建系统模块 -> 模块对象 */
export function createAppSubsystem(payload) {
  return http.post('/assets/app-subsystems', payload);
}

/** 更新系统模块 -> 模块对象 */
export function updateAppSubsystem(id, payload) {
  return http.put(`/assets/app-subsystems/${id}`, payload);
}

// ---------- 版本管理 ----------
/** 获取应用系统版本列表 -> 版本数组（含 id、latest 等字段） */
export function fetchAppSystemVersions(systemId) {
  return http.get(`/assets/app-systems/${systemId}/versions`);
}

/** 新建应用系统版本 */
export function createAppSystemVersion(systemId, payload) {
  return http.post(`/assets/app-systems/${systemId}/versions`, payload);
}

/** 更新应用系统版本 */
export function updateAppSystemVersion(systemId, versionId, payload) {
  return http.put(`/assets/app-systems/${systemId}/versions/${versionId}`, payload);
}

/** 删除应用系统版本 */
export function deleteAppSystemVersion(systemId, versionId) {
  return http.delete(`/assets/app-systems/${systemId}/versions/${versionId}`);
}

/** 将指定应用系统版本设为最新版本 */
export function setLatestAppSystemVersion(systemId, versionId) {
  return http.post(`/assets/app-systems/${systemId}/versions/${versionId}/set-latest`);
}

/** 获取系统模块版本列表 -> 版本数组 */
export function fetchAppSubsystemVersions(subsystemId) {
  return http.get(`/assets/app-subsystems/${subsystemId}/versions`);
}

/** 新建系统模块版本 */
export function createAppSubsystemVersion(subsystemId, payload) {
  return http.post(`/assets/app-subsystems/${subsystemId}/versions`, payload);
}

/** 更新系统模块版本 */
export function updateAppSubsystemVersion(subsystemId, versionId, payload) {
  return http.put(`/assets/app-subsystems/${subsystemId}/versions/${versionId}`, payload);
}

/** 删除系统模块版本 */
export function deleteAppSubsystemVersion(subsystemId, versionId) {
  return http.delete(`/assets/app-subsystems/${subsystemId}/versions/${versionId}`);
}

/** 将指定系统模块版本设为最新版本 */
export function setLatestAppSubsystemVersion(subsystemId, versionId) {
  return http.post(`/assets/app-subsystems/${subsystemId}/versions/${versionId}/set-latest`);
}

// ---------- 代码仓库 ----------
/** 获取应用系统下的仓库列表 -> 数组 */
export function fetchAppSystemRepos(systemId) {
  return http.get(`/assets/app-systems/${systemId}/repos`);
}

/** 新建应用系统仓库 */
export function createAppSystemRepo(systemId, payload) {
  return http.post(`/assets/app-systems/${systemId}/repos`, payload);
}

/** 更新应用系统仓库 */
export function updateAppSystemRepo(systemId, repoId, payload) {
  return http.put(`/assets/app-systems/${systemId}/repos/${repoId}`, payload);
}

/** 删除应用系统仓库 */
export function deleteAppSystemRepo(systemId, repoId) {
  return http.delete(`/assets/app-systems/${systemId}/repos/${repoId}`);
}

/** 获取系统模块下的仓库列表 -> 数组 */
export function fetchAppSubsystemRepos(subsystemId) {
  return http.get(`/assets/app-subsystems/${subsystemId}/repos`);
}

/** 新建系统模块仓库 */
export function createAppSubsystemRepo(subsystemId, payload) {
  return http.post(`/assets/app-subsystems/${subsystemId}/repos`, payload);
}

/** 更新系统模块仓库 */
export function updateAppSubsystemRepo(subsystemId, repoId, payload) {
  return http.put(`/assets/app-subsystems/${subsystemId}/repos/${repoId}`, payload);
}

/** 删除系统模块仓库 */
export function deleteAppSubsystemRepo(subsystemId, repoId) {
  return http.delete(`/assets/app-subsystems/${subsystemId}/repos/${repoId}`);
}

/** 按条件查询全部仓库（params 支持 keyword、scopeType、repoType 等） -> 仓库数组 */
export function fetchRepos(params) {
  return http.get('/assets/repos', { params });
}

// ---------- Excel 导入与模板下载 ----------
/** 下载仓库地址导入模板（触发浏览器下载，resolve undefined） */
export function downloadRepoImportTemplate() {
  return downloadXlsxTemplate('/assets/repos/import-template', '仓库地址导入模板.xlsx');
}

/** 导入仓库地址（FormData 字段 file） -> { success, ... } */
export function importRepos(file) {
  const formData = new FormData();
  formData.append('file', file);
  return http.post('/assets/repos/import', formData);
}

/** 下载项目资产导入模板（触发浏览器下载） */
export function downloadProjectImportTemplate() {
  return downloadXlsxTemplate('/assets/projects/import-template', '项目资产导入模板.xlsx');
}

/** 导入项目资产（FormData 字段 file） -> { success, ... } */
export function importProjects(file) {
  const formData = new FormData();
  formData.append('file', file);
  return http.post('/assets/projects/import', formData);
}

/** 下载应用系统导入模板（触发浏览器下载） */
export function downloadAppSystemImportTemplate() {
  return downloadXlsxTemplate('/assets/app-systems/import-template', '应用系统导入模板.xlsx');
}

/** 导入应用系统（FormData 字段 file） -> { success, ... } */
export function importAppSystems(file) {
  const formData = new FormData();
  formData.append('file', file);
  return http.post('/assets/app-systems/import', formData);
}

/** 下载系统模块导入模板（触发浏览器下载） */
export function downloadAppSubsystemImportTemplate() {
  return downloadXlsxTemplate('/assets/app-subsystems/import-template', '系统模块导入模板.xlsx');
}

/** 导入系统模块（FormData 字段 file） -> { success, ... } */
export function importAppSubsystems(file) {
  const formData = new FormData();
  formData.append('file', file);
  return http.post('/assets/app-subsystems/import', formData);
}
