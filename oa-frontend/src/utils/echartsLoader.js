let echartsPromise = null

export const loadEcharts = () =>
  (echartsPromise ??= import('./echartsBundle.js').then((mod) => mod.default))

export async function initEchartsInstance(dom) {
  if (!dom) return null
  const echarts = await loadEcharts()
  if (!dom || dom.isConnected === false) return null
  return echarts.getInstanceByDom(dom) || echarts.init(dom)
}
