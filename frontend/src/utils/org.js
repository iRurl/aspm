// 组织机构树相关纯函数工具

/**
 * 将扁平组织列表构建为 el-tree / el-select 可用的树结构。
 * 节点格式：{ value: id, label: name, children?: [...] }，叶子节点不保留空 children 属性。
 * 根节点判定：parentId 为 falsy（null/undefined/0/''）或 parentId 不在列表中。
 * @param {Array<{ id: any, name: string, parentId?: any }>} orgUnits 扁平组织列表
 */
export function buildOrgTree(orgUnits) {
  const nodeMap = new Map();
  for (const item of orgUnits) {
    nodeMap.set(item.id, { value: item.id, label: item.name, children: [] });
  }
  const roots = [];
  for (const item of orgUnits) {
    const node = nodeMap.get(item.id);
    if (item.parentId && nodeMap.has(item.parentId)) {
      nodeMap.get(item.parentId).children.push(node);
    } else {
      roots.push(node);
    }
  }
  const pruneEmptyChildren = (nodes) => {
    for (const node of nodes) {
      if (node.children && node.children.length) {
        pruneEmptyChildren(node.children);
      } else {
        delete node.children;
      }
    }
  };
  pruneEmptyChildren(roots);
  return roots;
}

/**
 * 收集指定组织节点及其全部下级组织 ID（含自身，带防环保护）。
 * 若 rootId 不在 orgUnits 中，集合中仍包含 rootId 本身。
 * @param {Array<{ id: any, parentId?: any }>} orgUnits 扁平组织列表
 * @param {any} rootId 起始组织 ID
 * @returns {Set<any>}
 */
export function collectOrgSubtreeIds(orgUnits, rootId) {
  const childrenMap = new Map();
  for (const item of orgUnits) {
    if (!item.parentId) continue;
    const list = childrenMap.get(item.parentId) || [];
    list.push(item.id);
    childrenMap.set(item.parentId, list);
  }
  const result = new Set();
  const visit = (id) => {
    if (!result.has(id)) {
      result.add(id);
      for (const childId of childrenMap.get(id) || []) visit(childId);
    }
  };
  visit(rootId);
  return result;
}

/**
 * 判断目标组织是否在选中的组织范围（含下级）内。
 * @param {Array} orgUnits 扁平组织列表
 * @param {any} selectedOrgId 选中的组织 ID；为 null/undefined 时视为不限制，恒返回 true
 * @param {any} targetOrgId 待判断的组织 ID；selectedOrgId 非空而 targetOrgId 为 null/undefined 时返回 false
 */
export function isOrgInSelectedScope(orgUnits, selectedOrgId, targetOrgId) {
  return selectedOrgId == null
    ? true
    : targetOrgId == null
      ? false
      : collectOrgSubtreeIds(orgUnits, selectedOrgId).has(targetOrgId);
}

function labelIncludes(label, lowerKeyword) {
  return (label || '').toLowerCase().includes(lowerKeyword);
}

function subtreeHasMatch(node, lowerKeyword) {
  for (const child of node.children || []) {
    if (labelIncludes(child.label, lowerKeyword) || subtreeHasMatch(child, lowerKeyword)) return true;
  }
  return false;
}

function getAncestorLabels(treeNode) {
  if (!treeNode) return [];
  if (treeNode.ancestorLabels?.length) return treeNode.ancestorLabels;
  const labels = [];
  const visited = new Set();
  let parent = treeNode.parent;
  while (parent && !visited.has(parent)) {
    visited.add(parent);
    if (parent.data?.label) labels.push(parent.data.label);
    parent = parent.parent;
  }
  return labels;
}

/**
 * Element Plus el-tree 的 filter-node-method 回调：匹配节点自身 label、祖先 label 或任意子孙节点 label。
 * @param {string} query 过滤关键字（自动 trim 并忽略大小写，空串恒显示）
 * @param {{ label: string, children?: Array }} node 当前树节点数据
 * @param {object} treeNode el-tree 内部 Node 实例（支持其 ancestorLabels 或沿 parent 链读取 data.label）
 */
export function filterOrgTreeNode(query, node, treeNode) {
  const keyword = (query || '').trim().toLowerCase();
  return (
    !keyword ||
    labelIncludes(node.label, keyword) ||
    getAncestorLabels(treeNode).some((label) => labelIncludes(label, keyword)) ||
    subtreeHasMatch(node, keyword)
  );
}
