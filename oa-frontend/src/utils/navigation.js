export const findFirstVisibleLeafMenuPath = (menus, isNavigable = () => true) => {
  if (!Array.isArray(menus)) return null

  for (const menu of menus) {
    if (!menu || menu.isHidden) continue

    const children = Array.isArray(menu.children) ? menu.children.filter((child) => child && !child.isHidden) : []
    if (children.length > 0) {
      const childPath = findFirstVisibleLeafMenuPath(children, isNavigable)
      if (childPath) return childPath
      continue
    }

    if (typeof menu.path === 'string' && menu.path.startsWith('/') && isNavigable(menu.path)) {
      return menu.path
    }
  }

  return null
}
