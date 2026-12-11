import * as XLSX from 'xlsx'

export const getReimbursementImportCellValue = (sheet, rowIndex, columnIndex, field) => {
  const cell = sheet[XLSX.utils.encode_cell({ r: rowIndex, c: columnIndex })]
  const preferFormattedValue = field === 'amount' || field === 'expenseDate'
  if (preferFormattedValue && cell?.w !== undefined && String(cell.w).trim() !== '') return cell.w
  return cell?.v
}
