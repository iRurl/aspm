// 数据范围（DataScope）前端匹配判断工具
// scope 结构示例：{ all: boolean, projectIds?: number[], orgUnitIds?: number[], appSystemIds?: number[], appSubsystemIds?: number[] }

/** 判断是否为全量数据范围：scope 为空对象（falsy）或 scope.all === true 时返回 true */
export function isAllDataScope(scope) {
  return !scope || scope.all === true;
}

/**
 * 判断资产系统（appSystem）是否在当前数据范围内。
 * 匹配规则（命中任一即可）：全量范围、scope.appSystemIds 包含系统 id、
 * 或 scope.orgUnitIds 包含系统归属部门（devDeptId ?? bizDeptId ?? deptId）。
 * @param {object|null} scope 数据范围对象
 * @param {object} appSystem 资产系统对象
 */
export function matchesAppSystemDataScope(scope, appSystem) {
  if (isAllDataScope(scope) || !scope || scope.appSystemIds?.includes(appSystem.id)) return true;
  const deptId = appSystem.devDeptId ?? appSystem.bizDeptId ?? appSystem.deptId;
  return deptId != null && !!scope.orgUnitIds?.includes(deptId);
}

/**
 * 判断项目资产是否在当前数据范围内。
 * 匹配规则（命中任一即可）：全量范围、scope.projectIds 包含项目 id、
 * scope.orgUnitIds 包含项目 ownerDeptId、项目 appSystemIds 与 scope.appSystemIds 有交集；
 * 若前四项均未命中且传入了 appSystems 列表，还会用项目下各系统的部门归属做继承匹配。
 * @param {object|null} scope 数据范围对象
 * @param {object} project 项目对象（含 id、ownerDeptId、appSystemIds）
 * @param {Array} [appSystems] 可选的全量应用系统列表（用于按系统部门继承判断）
 */
export function matchesProjectDataScope(scope, project, appSystems) {
  if (
    isAllDataScope(scope) ||
    !scope ||
    scope.projectIds?.includes(project.id) ||
    (project.ownerDeptId != null && scope.orgUnitIds?.includes(project.ownerDeptId)) ||
    project.appSystemIds?.some((id) => scope.appSystemIds?.includes(id))
  ) {
    return true;
  }
  if (appSystems != null && appSystems.length && project.appSystemIds != null && project.appSystemIds.length) {
    const systemMap = new Map(appSystems.map((item) => [item.id, item]));
    return project.appSystemIds.some((id) => {
      const system = systemMap.get(id);
      return !!system && matchesAppSystemDataScope(scope, system);
    });
  }
  return false;
}

/**
 * 判断系统模块（子系统）是否在当前数据范围内。
 * 匹配规则（命中任一即可）：全量范围、scope.appSubsystemIds 包含模块 id、
 * 或（module.appSystemId 为真值时）scope.appSystemIds 包含所属系统 id；
 * 否则按部门链（模块 devDeptId ?? bizDeptId ?? 父系统 devDeptId ?? bizDeptId ?? deptId ?? 模块 deptId）匹配 scope.orgUnitIds。
 * @param {object|null} scope 数据范围对象
 * @param {object} subsystem 系统模块对象
 * @param {object} [parentSystem] 可选的所属应用系统对象（用于部门继承）
 */
export function matchesAppSubsystemDataScope(scope, subsystem, parentSystem) {
  if (
    isAllDataScope(scope) ||
    !scope ||
    scope.appSubsystemIds?.includes(subsystem.id) ||
    (subsystem.appSystemId && scope.appSystemIds?.includes(subsystem.appSystemId))
  ) {
    return true;
  }
  const deptId =
    subsystem.devDeptId ??
    subsystem.bizDeptId ??
    parentSystem?.devDeptId ??
    parentSystem?.bizDeptId ??
    parentSystem?.deptId ??
    subsystem.deptId;
  return deptId != null && !!scope.orgUnitIds?.includes(deptId);
}
