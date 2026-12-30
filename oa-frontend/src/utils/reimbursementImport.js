const encodeColumn = (columnIndex) => {
  let col = columnIndex + 1
  let letters = ''
  while (col > 0) {
    const rem = (col - 1) % 26
    letters = String.fromCharCode(65 + rem) + letters
    col = Math.floor((col - 1) / 26)
  }
  return letters
}

export const getReimbursementImportCellValue = (sheet, rowIndex, columnIndex, field) => {
  const cell = sheet[`${encodeColumn(columnIndex)}${rowIndex + 1}`]
  const preferFormattedValue = field === 'amount' || field === 'expenseDate'
  if (preferFormattedValue && cell?.w !== undefined && String(cell.w).trim() !== '') return cell.w
  return cell?.v
}
