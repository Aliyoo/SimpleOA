let mammothPromise = null
let jszipPromise = null
let xlsxPromise = null

export const loadMammoth = () =>
  (mammothPromise ??= import('mammoth/mammoth.browser').then((mod) => mod.default || mod))

export const loadJSZip = () =>
  (jszipPromise ??= import('jszip').then((mod) => mod.default || mod))

export const loadXlsx = () => (xlsxPromise ??= import('xlsx'))
