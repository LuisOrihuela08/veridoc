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
