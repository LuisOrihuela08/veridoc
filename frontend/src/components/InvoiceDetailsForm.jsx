import { useState } from 'react';
import {
  AlertTriangle,
  Check,
  CheckCircle2,
  Copy,
  Download,
  FileSpreadsheet,
  Loader2,
  XCircle,
} from 'lucide-react';
import {
  copyInvoiceJson,
  exportSingleInvoiceToCsv,
  exportSingleInvoiceToExcel,
} from '../utils/exportUtils';

function formatMoney(amount, currency) {
  if (amount === null || amount === undefined) return '—';
  const num = Number(amount);
  if (Number.isNaN(num)) return String(amount);
  const formatted = num.toLocaleString('es-PE', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  });
  return currency ? `${currency} ${formatted}` : formatted;
}

export default function InvoiceDetailsForm({ document, onApprove, isApproving }) {
  const [copied, setCopied] = useState(false);
  const { status, invoiceData, discrepancies = [], errorMessage } = document;

  async function handleCopyJson() {
    const ok = await copyInvoiceJson(document);
    if (ok) {
      setCopied(true);
      setTimeout(() => setCopied(false), 2000);
    }
  }

  return (
    <div className="space-y-4">
      {/* Alerta de Revisión Manual + Botón Human-in-the-Loop */}
      {status === 'NEEDS_MANUAL_REVIEW' && (
        <div className="rounded-xl border border-amber-500/35 bg-amber-950/30 p-4">
          <div className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
            <div className="space-y-1.5">
              <div className="flex items-center gap-2 text-xs font-semibold uppercase tracking-wide text-amber-300">
                <AlertTriangle className="h-4 w-4 shrink-0" />
                Discrepancia financiera detectada
              </div>
              <ul className="list-disc space-y-1 pl-4 text-xs text-amber-200/90">
                {discrepancies.map((item, idx) => (
                  <li key={idx}>{item}</li>
                ))}
              </ul>
            </div>

            <button
              type="button"
              onClick={() => onApprove(document.documentId)}
              disabled={isApproving}
              className="inline-flex shrink-0 items-center justify-center gap-1.5 rounded-lg bg-[#3ecf8e] px-3.5 py-2 text-xs font-semibold text-[#0a0a0a] transition hover:bg-[#34b27b] disabled:opacity-50"
            >
              {isApproving ? (
                <Loader2 className="h-3.5 w-3.5 animate-spin" />
              ) : (
                <CheckCircle2 className="h-3.5 w-3.5" />
              )}
              Aprobar manualmente
            </button>
          </div>
        </div>
      )}

      {/* Alerta de Fallo Técnico */}
      {status === 'FAILED' && (
        <div className="rounded-xl border border-rose-500/35 bg-rose-950/35 p-4 text-xs text-rose-200">
          <div className="flex items-center gap-2 font-semibold uppercase tracking-wide text-rose-300">
            <XCircle className="h-4 w-4" />
            Error de procesamiento
          </div>
          <p className="mt-1.5 font-mono text-[11px] text-rose-200/90 break-words">
            {errorMessage || 'Ocurrió un error inesperado durante el procesamiento.'}
          </p>
        </div>
      )}

      {/* Sin datos aún */}
      {!invoiceData ? (
        <div className="rounded-xl border border-[#242424] bg-[#111111] p-10 text-center">
          <Loader2 className="mx-auto h-5 w-5 animate-spin text-[#3ecf8e]" />
          <p className="mt-3 text-sm font-medium text-neutral-200">
            Esperando extracción OCR + Spring AI...
          </p>
          <p className="mt-1 text-xs text-neutral-500">
            El panel se sincronizará automáticamente al completar la validación.
          </p>
        </div>
      ) : (
        <>
          {/* Cabecera del Comprobante */}
          <div className="rounded-xl border border-[#242424] bg-[#111111] p-4">
            <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
              <div className="flex items-center gap-2">
                <h4 className="font-mono text-[11px] font-semibold uppercase tracking-wider text-neutral-400">
                  Structured Output · InvoiceData
                </h4>
                <span className="rounded border border-[#3ecf8e]/30 bg-[#0d281e] px-2 py-0.5 font-mono text-[10px] text-[#3ecf8e]">
                  BigDecimal
                </span>
              </div>

              <div className="flex items-center gap-1.5">
                <button
                  type="button"
                  onClick={handleCopyJson}
                  className="inline-flex items-center gap-1 rounded-md border border-[#262626] bg-[#161616] px-2.5 py-1 text-[11px] font-medium text-neutral-300 transition hover:border-[#3ecf8e]/50 hover:text-[#3ecf8e]"
                >
                  {copied ? (
                    <>
                      <Check className="h-3 w-3 text-[#3ecf8e]" />
                      Copiado
                    </>
                  ) : (
                    <>
                      <Copy className="h-3 w-3" />
                      Copiar JSON
                    </>
                  )}
                </button>
                <button
                  type="button"
                  onClick={() => exportSingleInvoiceToExcel(document)}
                  className="inline-flex items-center gap-1 rounded-md border border-[#3ecf8e]/35 bg-[#0d281e] px-2.5 py-1 text-[11px] font-medium text-[#3ecf8e] transition hover:bg-[#3ecf8e] hover:text-[#0a0a0a]"
                >
                  <FileSpreadsheet className="h-3 w-3" />
                  Excel (.xlsx)
                </button>
                <button
                  type="button"
                  onClick={() => exportSingleInvoiceToCsv(document)}
                  className="inline-flex items-center gap-1 rounded-md border border-[#262626] bg-[#161616] px-2.5 py-1 text-[11px] font-medium text-neutral-300 transition hover:border-[#3ecf8e]/50 hover:text-[#3ecf8e]"
                >
                  <Download className="h-3 w-3" />
                  CSV
                </button>
              </div>
            </div>

            <div className="grid grid-cols-1 gap-2.5 sm:grid-cols-2">
              <Field label="Proveedor" value={invoiceData.supplierName} />
              <Field label="ID Fiscal (RUC / Tax ID)" value={invoiceData.supplierTaxId} mono />
              <Field label="N° Comprobante" value={invoiceData.invoiceNumber} mono />
              <Field label="Fecha Emisión" value={invoiceData.issueDate} mono />
              <Field label="Moneda" value={invoiceData.currency} mono />
            </div>
          </div>

          {/* Tabla de Ítems */}
          <div className="overflow-hidden rounded-xl border border-[#242424] bg-[#111111]">
            <div className="flex items-center justify-between border-b border-[#242424] px-4 py-2.5">
              <h4 className="font-mono text-[11px] font-semibold uppercase tracking-wider text-neutral-400">
                Line Items ({invoiceData.items?.length || 0})
              </h4>
            </div>
            {invoiceData.items && invoiceData.items.length > 0 ? (
              <div className="overflow-x-auto">
                <table className="w-full text-left text-xs">
                  <thead className="bg-[#0d0d0d] font-mono text-[11px] text-neutral-500">
                    <tr>
                      <th className="px-4 py-2 font-medium">Descripción</th>
                      <th className="px-3 py-2 text-right font-medium">Cant.</th>
                      <th className="px-3 py-2 text-right font-medium">P. Unit.</th>
                      <th className="px-4 py-2 text-right font-medium">Total</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-[#1e1e1e] text-neutral-200">
                    {invoiceData.items.map((item, idx) => (
                      <tr key={idx} className="hover:bg-[#161616]">
                        <td className="px-4 py-2.5">{item.description || '—'}</td>
                        <td className="px-3 py-2.5 text-right font-mono tabular-nums text-neutral-400">
                          {item.quantity ?? '—'}
                        </td>
                        <td className="px-3 py-2.5 text-right font-mono tabular-nums text-neutral-400">
                          {formatMoney(item.unitPrice)}
                        </td>
                        <td className="px-4 py-2.5 text-right font-mono font-medium tabular-nums text-neutral-100">
                          {formatMoney(item.lineTotal)}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            ) : (
              <p className="px-4 py-4 text-xs text-neutral-500">Sin líneas detalladas.</p>
            )}
          </div>

          {/* Resumen Financiero */}
          <div className="rounded-xl border border-[#242424] bg-[#111111] p-4">
            <div className="space-y-2 text-xs">
              <div className="flex justify-between text-neutral-400">
                <span>Subtotal</span>
                <span className="font-mono tabular-nums text-neutral-200">
                  {formatMoney(invoiceData.subtotal, invoiceData.currency)}
                </span>
              </div>
              <div className="flex justify-between text-neutral-400">
                <span>Impuestos (IGV / Tax)</span>
                <span className="font-mono tabular-nums text-neutral-200">
                  {formatMoney(invoiceData.taxAmount, invoiceData.currency)}
                </span>
              </div>
              <div className="flex items-center justify-between border-t border-[#242424] pt-2.5 text-sm font-semibold">
                <span className="text-neutral-200">Total a Pagar</span>
                <span className="font-mono text-base font-bold tabular-nums text-[#3ecf8e]">
                  {formatMoney(invoiceData.totalAmount, invoiceData.currency)}
                </span>
              </div>
            </div>
          </div>
        </>
      )}
    </div>
  );
}

function Field({ label, value, mono = false }) {
  return (
    <div className="rounded-lg border border-[#1f1f1f] bg-[#0c0c0c] px-3 py-2">
      <div className="text-[10px] font-medium uppercase tracking-wider text-neutral-500">
        {label}
      </div>
      <div className={`mt-0.5 text-xs font-medium text-neutral-100 ${mono ? 'font-mono' : ''}`}>
        {value || '—'}
      </div>
    </div>
  );
}
