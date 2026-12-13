import * as XLSX from 'xlsx';

function escapeCsv(value) {
  if (value === null || value === undefined) return '';
  const str = String(value);
  if (/[",\r\n]/.test(str)) {
    return `"${str.replace(/"/g, '""')}"`;
  }
  return str;
}

function triggerCsvDownload(csvContent, fileName) {
  // BOM UTF-8 (\uFEFF) para que Microsoft Excel reconozca acentos y caracteres latinos automáticamente
  const blob = new Blob([`\uFEFF${csvContent}`], { type: 'text/csv;charset=utf-8;' });
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.setAttribute('download', fileName);
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  URL.revokeObjectURL(url);
}

function autoFitColumns(rows) {
  if (!rows || rows.length === 0) return [];
  const headers = Object.keys(rows[0]);
  return headers.map((header) => {
    const maxLen = rows.reduce((max, row) => {
      const val = row[header] !== null && row[header] !== undefined ? String(row[header]) : '';
      return Math.max(max, val.length);
    }, header.length);
    return { wch: Math.min(Math.max(maxLen + 3, 12), 48) };
  });
}

function toNumberOrEmpty(value) {
  if (value === null || value === undefined || value === '') return '';
  const num = Number(value);
  return Number.isNaN(num) ? value : num;
}

// =============================================================================
// Exportación a Excel nativo (.xlsx) con hojas separadas y anchos ajustados
// =============================================================================
export function exportDocumentsToExcel(documents) {
  const summaryRows = documents.map((doc) => {
    const inv = doc.invoiceData || {};
    return {
      Estado: doc.status || '',
      Archivo: doc.fileName || '',
      Proveedor: inv.supplierName || '',
      'RUC / Tax ID': inv.supplierTaxId || '',
      'N° Comprobante': inv.invoiceNumber || '',
      'Fecha Emisión': inv.issueDate || '',
      Moneda: inv.currency || '',
      Subtotal: toNumberOrEmpty(inv.subtotal),
      Impuestos: toNumberOrEmpty(inv.taxAmount),
      Total: toNumberOrEmpty(inv.totalAmount),
      Discrepancias: (doc.discrepancies || []).join(' | '),
      'Document ID': doc.documentId || '',
    };
  });

  const itemRows = [];
  for (const doc of documents) {
    const inv = doc.invoiceData;
    if (!inv?.items?.length) continue;
    for (const item of inv.items) {
      itemRows.push({
        'N° Comprobante': inv.invoiceNumber || '',
        Proveedor: inv.supplierName || '',
        Moneda: inv.currency || '',
        Descripción: item.description || '',
        Cantidad: toNumberOrEmpty(item.quantity),
        'Precio Unitario': toNumberOrEmpty(item.unitPrice),
        'Total Línea': toNumberOrEmpty(item.lineTotal),
      });
    }
  }

  const workbook = XLSX.utils.book_new();

  const summarySheet = XLSX.utils.json_to_sheet(summaryRows);
  summarySheet['!cols'] = autoFitColumns(summaryRows);
  XLSX.utils.book_append_sheet(workbook, summarySheet, 'Facturas');

  if (itemRows.length > 0) {
    const itemsSheet = XLSX.utils.json_to_sheet(itemRows);
    itemsSheet['!cols'] = autoFitColumns(itemRows);
    XLSX.utils.book_append_sheet(workbook, itemsSheet, 'Detalle Items');
  }

  const stamp = new Date().toISOString().slice(0, 10);
  XLSX.writeFile(workbook, `veridoc-facturas-${stamp}.xlsx`);
}

export function exportSingleInvoiceToExcel(doc) {
  const inv = doc?.invoiceData;
  if (!inv) return;

  const summaryRows = [
    { Campo: 'Estado', Valor: doc.status || '' },
    { Campo: 'Archivo', Valor: doc.fileName || '' },
    { Campo: 'Proveedor', Valor: inv.supplierName || '' },
    { Campo: 'RUC / Tax ID', Valor: inv.supplierTaxId || '' },
    { Campo: 'N° Comprobante', Valor: inv.invoiceNumber || '' },
    { Campo: 'Fecha Emisión', Valor: inv.issueDate || '' },
    { Campo: 'Moneda', Valor: inv.currency || '' },
    { Campo: 'Subtotal', Valor: toNumberOrEmpty(inv.subtotal) },
    { Campo: 'Impuestos', Valor: toNumberOrEmpty(inv.taxAmount) },
    { Campo: 'Total', Valor: toNumberOrEmpty(inv.totalAmount) },
    { Campo: 'Discrepancias', Valor: (doc.discrepancies || []).join(' | ') || 'Ninguna' },
    { Campo: 'Document ID', Valor: doc.documentId || '' },
  ];

  const itemRows = (inv.items || []).map((item) => ({
    Descripción: item.description || '',
    Cantidad: toNumberOrEmpty(item.quantity),
    'Precio Unitario': toNumberOrEmpty(item.unitPrice),
    'Total Línea': toNumberOrEmpty(item.lineTotal),
  }));

  const workbook = XLSX.utils.book_new();

  const summarySheet = XLSX.utils.json_to_sheet(summaryRows);
  summarySheet['!cols'] = autoFitColumns(summaryRows);
  XLSX.utils.book_append_sheet(workbook, summarySheet, 'Resumen');

  if (itemRows.length > 0) {
    const itemsSheet = XLSX.utils.json_to_sheet(itemRows);
    itemsSheet['!cols'] = autoFitColumns(itemRows);
    XLSX.utils.book_append_sheet(workbook, itemsSheet, 'Items');
  }

  const safeNum = (inv.invoiceNumber || doc.documentId).replace(/[^a-zA-Z0-9._-]/g, '_');
  XLSX.writeFile(workbook, `veridoc-${safeNum}.xlsx`);
}

// =============================================================================
// Exportación a CSV (UTF-8 con BOM) y Copiado JSON
// =============================================================================
export function exportDocumentsToCsv(documents) {
  const headers = [
    'Estado',
    'Archivo',
    'Proveedor',
    'RUC / Tax ID',
    'N° Comprobante',
    'Fecha Emision',
    'Moneda',
    'Subtotal',
    'Impuestos',
    'Total',
    'Discrepancias',
    'Document ID',
  ];

  const rows = documents.map((doc) => {
    const inv = doc.invoiceData || {};
    return [
      doc.status,
      doc.fileName,
      inv.supplierName ?? '',
      inv.supplierTaxId ?? '',
      inv.invoiceNumber ?? '',
      inv.issueDate ?? '',
      inv.currency ?? '',
      inv.subtotal ?? '',
      inv.taxAmount ?? '',
      inv.totalAmount ?? '',
      (doc.discrepancies || []).join(' | '),
      doc.documentId,
    ].map(escapeCsv);
  });

  const csv = [headers.map(escapeCsv).join(','), ...rows.map((r) => r.join(','))].join('\r\n');
  const stamp = new Date().toISOString().slice(0, 10);
  triggerCsvDownload(csv, `veridoc-facturas-${stamp}.csv`);
}

export function exportSingleInvoiceToCsv(doc) {
  const inv = doc.invoiceData;
  if (!inv) return;

  const lines = [
    ['Campo', 'Valor'].join(','),
    ['Proveedor', escapeCsv(inv.supplierName)].join(','),
    ['RUC / Tax ID', escapeCsv(inv.supplierTaxId)].join(','),
    ['N° Comprobante', escapeCsv(inv.invoiceNumber)].join(','),
    ['Fecha Emision', escapeCsv(inv.issueDate)].join(','),
    ['Moneda', escapeCsv(inv.currency)].join(','),
    ['Subtotal', escapeCsv(inv.subtotal)].join(','),
    ['Impuestos', escapeCsv(inv.taxAmount)].join(','),
    ['Total', escapeCsv(inv.totalAmount)].join(','),
    '',
    ['Descripcion', 'Cantidad', 'Precio Unitario', 'Total Linea'].join(','),
    ...(inv.items || []).map((item) =>
      [
        escapeCsv(item.description),
        escapeCsv(item.quantity),
        escapeCsv(item.unitPrice),
        escapeCsv(item.lineTotal),
      ].join(',')
    ),
  ];

  const safeNum = (inv.invoiceNumber || doc.documentId).replace(/[^a-zA-Z0-9._-]/g, '_');
  triggerCsvDownload(lines.join('\r\n'), `veridoc-${safeNum}.csv`);
}

export async function copyInvoiceJson(doc) {
  if (!doc?.invoiceData) return false;
  const formatted = JSON.stringify(doc.invoiceData, null, 2);
  await navigator.clipboard.writeText(formatted);
  return true;
}
