// TOP の要約にも使うため、ここから Chart.js やグラフ専用の変換処理を読み込まない。
type LabeledRow = HTMLTableRowElement & { dataset: DOMStringMap & { label: string } }

export function chartRows(tableId: 'chart-data' | 'daily-data' | 'nutrition-days') {
  return Array.from(document.querySelectorAll<LabeledRow>('#' + tableId + ' tr[data-label]'), row => row.dataset)
}
