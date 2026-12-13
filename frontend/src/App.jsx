import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  AlertTriangle,
  CheckCircle2,
  Clock,
  Cpu,
  Download,
  FileSpreadsheet,
  FileText,
  Layers,
  Loader2,
  RefreshCw,
  Search,
  ShieldCheck,
  XCircle,
} from 'lucide-react';
import {
  approveDocument,
  deleteDocument,
  getDocument,
  listDocuments,
} from './api/documentsApi';
import DocumentUploader from './components/DocumentUploader';
import SplitViewer from './components/SplitViewer';
import StatusBadge from './components/StatusBadge';
import { exportDocumentsToCsv, exportDocumentsToExcel } from './utils/exportUtils';

const NAV_FILTERS = [
  { value: '', label: 'Todos los documentos', Icon: Layers },
  { value: 'VALIDATED', label: 'Validados', Icon: CheckCircle2 },
  { value: 'NEEDS_MANUAL_REVIEW', label: 'Revisión Manual', Icon: AlertTriangle },
  { value: 'PROCESSING', label: 'Procesando', Icon: Loader2 },
  { value: 'PENDING', label: 'Pendientes', Icon: Clock },
  { value: 'FAILED', label: 'Fallidos', Icon: XCircle },
];

export default function App() {
  const [allDocuments, setAllDocuments] = useState([]);
  const [statusFilter, setStatusFilter] = useState('');
  const [searchQuery, setSearchQuery] = useState('');
  const [selectedDoc, setSelectedDoc] = useState(null);
  const [isLoading, setIsLoading] = useState(true);
  const [isApproving, setIsApproving] = useState(false);
  const [isDeleting, setIsDeleting] = useState(false);
  const [error, setError] = useState('');

  const fetchDocuments = useCallback(async (silent = false) => {
    try {
      if (!silent) setIsLoading(true);
      const data = await listDocuments('');
      setAllDocuments(data || []);
      setError('');
    } catch (err) {
      setError(err.message || 'No se pudo conectar con el backend de VeriDoc.');
    } finally {
      if (!silent) setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchDocuments(false);
  }, [fetchDocuments]);

  // Polling ligero cada 4s SOLO mientras haya documentos en PENDING o PROCESSING
  const hasInFlightDocs = allDocuments.some(
    (d) => d.status === 'PENDING' || d.status === 'PROCESSING'
  );

  useEffect(() => {
    if (!hasInFlightDocs) return;
    const interval = setInterval(async () => {
      await fetchDocuments(true);
      if (selectedDoc && (selectedDoc.status === 'PENDING' || selectedDoc.status === 'PROCESSING')) {
        try {
          const fresh = await getDocument(selectedDoc.documentId);
          setSelectedDoc(fresh);
        } catch {
          // Ignorar error transitorio durante polling
        }
      }
    }, 4000);
    return () => clearInterval(interval);
  }, [hasInFlightDocs, fetchDocuments, selectedDoc]);

  const countsByStatus = useMemo(() => {
    const counts = { '': allDocuments.length };
    for (const doc of allDocuments) {
      counts[doc.status] = (counts[doc.status] || 0) + 1;
    }
    return counts;
  }, [allDocuments]);

  const filteredDocuments = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return allDocuments.filter((doc) => {
      if (statusFilter && doc.status !== statusFilter) return false;
      if (!q) return true;
      return (
        doc.fileName?.toLowerCase().includes(q) ||
        doc.documentId?.toLowerCase().includes(q) ||
        doc.invoiceData?.supplierName?.toLowerCase().includes(q) ||
        doc.invoiceData?.invoiceNumber?.toLowerCase().includes(q)
      );
    });
  }, [allDocuments, statusFilter, searchQuery]);

  async function handleOpenDocument(documentId) {
    try {
      const detail = await getDocument(documentId);
      setSelectedDoc(detail);
    } catch (err) {
      setError(err.message || 'Error cargando el detalle del documento.');
    }
  }

  async function handleUploaded(documentIds) {
    await fetchDocuments(true);
    if (documentIds.length === 1) {
      await handleOpenDocument(documentIds[0]);
    } else {
      setSelectedDoc(null);
    }
  }

  async function handleApprove(documentId) {
    try {
      setIsApproving(true);
      await approveDocument(documentId);
      const updated = await getDocument(documentId);
      setSelectedDoc(updated);
      await fetchDocuments(true);
    } catch (err) {
      setError(err.message || 'No se pudo aprobar el documento.');
    } finally {
      setIsApproving(false);
    }
  }

  async function handleDelete(documentId) {
    try {
      setIsDeleting(true);
      await deleteDocument(documentId);
      setSelectedDoc(null);
      await fetchDocuments(true);
    } catch (err) {
      setError(err.message || 'No se pudo eliminar el documento.');
    } finally {
      setIsDeleting(false);
    }
  }

  return (
    <div className="flex min-h-screen flex-col bg-[#0a0a0a] text-neutral-100 lg:h-screen lg:flex-row lg:overflow-hidden">
      {/* Sidebar estilo Developer Console (Negro + Verde Supabase) */}
      <aside className="flex w-full shrink-0 flex-col border-b border-[#222222] bg-[#0e0e0e] lg:w-72 lg:border-b-0 lg:border-r">
        {/* Branding */}
        <div className="flex items-center justify-between border-b border-[#222222] px-5 py-4">
          <div className="flex items-center gap-2.5">
            <div className="flex h-8 w-8 items-center justify-center rounded-lg bg-[#3ecf8e] text-[#0a0a0a] shadow-sm shadow-[#3ecf8e]/20">
              <ShieldCheck className="h-4.5 w-4.5 stroke-[2.4]" />
            </div>
            <div>
              <h1 className="text-sm font-bold tracking-tight text-neutral-100">VeriDoc</h1>
              <p className="font-mono text-[10px] text-[#3ecf8e]">IDP · CONSOLE</p>
            </div>
          </div>

          {hasInFlightDocs && (
            <span className="inline-flex items-center gap-1.5 rounded-full border border-[#3ecf8e]/30 bg-[#0d281e] px-2 py-0.5 font-mono text-[10px] text-[#3ecf8e]">
              <span className="h-1.5 w-1.5 animate-pulse rounded-full bg-[#3ecf8e]" />
              LIVE
            </span>
          )}
        </div>

        {/* Uploader compacto siempre accesible */}
        <div className="border-b border-[#222222] p-4">
          <DocumentUploader onUploaded={handleUploaded} />
        </div>

        {/* Navegación por Estado con contadores */}
        <nav className="flex-1 space-y-1 overflow-y-auto p-3">
          <div className="px-2 pb-1.5 font-mono text-[10px] font-semibold uppercase tracking-wider text-neutral-500">
            Estados del Pipeline
          </div>
          {NAV_FILTERS.map(({ value, label, Icon }) => {
            const active = statusFilter === value && !selectedDoc;
            const count = countsByStatus[value] || 0;
            return (
              <button
                key={value}
                type="button"
                onClick={() => {
                  setStatusFilter(value);
                  setSelectedDoc(null);
                }}
                className={`flex w-full items-center justify-between rounded-lg px-2.5 py-2 text-xs font-medium transition ${
                  active
                    ? 'bg-[#0d281e] text-[#3ecf8e] border border-[#3ecf8e]/25'
                    : 'text-neutral-400 border border-transparent hover:bg-[#171717] hover:text-neutral-100'
                }`}
              >
                <span className="flex items-center gap-2.5 truncate">
                  <Icon className="h-3.5 w-3.5 shrink-0" />
                  <span className="truncate">{label}</span>
                </span>
                <span
                  className={`rounded px-1.5 py-0.5 font-mono text-[10px] tabular-nums ${
                    active
                      ? 'bg-[#3ecf8e]/20 text-[#3ecf8e]'
                      : 'bg-[#1a1a1a] text-neutral-500'
                  }`}
                >
                  {count}
                </span>
              </button>
            );
          })}
        </nav>

        {/* Footer arquitectura */}
        <div className="border-t border-[#222222] px-4 py-3">
          <div className="flex items-center gap-2 font-mono text-[10px] text-neutral-500">
            <Cpu className="h-3.5 w-3.5 text-[#3ecf8e]" />
            <span>Textract → Spring AI → BigDecimal</span>
          </div>
        </div>
      </aside>

      {/* Área Principal: Lista de Documentos o Split Workbench Inline */}
      <main className="flex flex-1 flex-col overflow-hidden bg-[#0a0a0a]">
        {selectedDoc ? (
          <SplitViewer
            document={selectedDoc}
            onClose={() => setSelectedDoc(null)}
            onApprove={handleApprove}
            onDelete={handleDelete}
            isApproving={isApproving}
            isDeleting={isDeleting}
          />
        ) : (
          <>
            {/* Top Command Bar */}
            <header className="flex flex-wrap items-center justify-between gap-3 border-b border-[#222222] bg-[#0d0d0d] px-6 py-3.5">
              <div className="relative flex-1 min-w-[220px] max-w-md">
                <Search className="pointer-events-none absolute left-3 top-1/2 h-3.5 w-3.5 -translate-y-1/2 text-neutral-500" />
                <input
                  type="text"
                  value={searchQuery}
                  onChange={(e) => setSearchQuery(e.target.value)}
                  placeholder="Buscar por archivo, proveedor, N° factura o ID..."
                  className="w-full rounded-lg border border-[#242424] bg-[#141414] py-1.5 pl-9 pr-3 text-xs text-neutral-100 placeholder-neutral-500 outline-none transition focus:border-[#3ecf8e]"
                />
              </div>

              <div className="flex items-center gap-3">
                <div className="hidden items-center gap-3 font-mono text-[11px] text-neutral-500 md:flex">
                  <span>
                    Validados:{' '}
                    <strong className="text-[#3ecf8e]">{countsByStatus.VALIDATED || 0}</strong>
                  </span>
                  <span className="text-neutral-700">|</span>
                  <span>
                    Revisión:{' '}
                    <strong className="text-amber-400">
                      {countsByStatus.NEEDS_MANUAL_REVIEW || 0}
                    </strong>
                  </span>
                </div>

                <button
                  type="button"
                  onClick={() => exportDocumentsToExcel(filteredDocuments)}
                  disabled={filteredDocuments.length === 0}
                  className="inline-flex items-center gap-1.5 rounded-lg border border-[#3ecf8e]/40 bg-[#0d281e] px-3 py-1.5 text-xs font-medium text-[#3ecf8e] transition hover:bg-[#3ecf8e] hover:text-[#0a0a0a] disabled:opacity-40"
                >
                  <FileSpreadsheet className="h-3.5 w-3.5" />
                  Excel (.xlsx)
                </button>

                <button
                  type="button"
                  onClick={() => exportDocumentsToCsv(filteredDocuments)}
                  disabled={filteredDocuments.length === 0}
                  className="inline-flex items-center gap-1.5 rounded-lg border border-[#262626] bg-[#141414] px-3 py-1.5 text-xs font-medium text-neutral-300 transition hover:border-[#3ecf8e]/50 hover:text-[#3ecf8e] disabled:opacity-40"
                >
                  <Download className="h-3.5 w-3.5" />
                  CSV
                </button>

                <button
                  type="button"
                  onClick={() => fetchDocuments(false)}
                  className="inline-flex items-center gap-1.5 rounded-lg border border-[#262626] bg-[#141414] px-3 py-1.5 text-xs font-medium text-neutral-300 transition hover:border-[#3ecf8e]/50 hover:text-[#3ecf8e]"
                >
                  <RefreshCw className={`h-3.5 w-3.5 ${isLoading ? 'animate-spin' : ''}`} />
                  Actualizar
                </button>
              </div>
            </header>

            {/* Contenido de la tabla */}
            <div className="flex-1 overflow-y-auto p-6">
              {error && (
                <div className="mb-4 rounded-xl border border-rose-500/35 bg-rose-950/35 px-4 py-3 text-xs text-rose-200">
                  {error}
                </div>
              )}

              <div className="overflow-hidden rounded-xl border border-[#222222] bg-[#111111]">
                {isLoading && allDocuments.length === 0 ? (
                  <div className="p-12 text-center text-xs text-neutral-500">
                    Cargando documentos...
                  </div>
                ) : filteredDocuments.length === 0 ? (
                  <div className="p-16 text-center">
                    <div className="mx-auto flex h-11 w-11 items-center justify-center rounded-xl border border-[#242424] bg-[#161616] text-neutral-500">
                      <FileText className="h-5 w-5" />
                    </div>
                    <p className="mt-3 text-sm font-medium text-neutral-200">
                      No se encontraron documentos
                    </p>
                    <p className="mt-1 text-xs text-neutral-500">
                      Sube una factura desde el panel izquierdo o limpia los filtros de búsqueda.
                    </p>
                  </div>
                ) : (
                  <div className="overflow-x-auto">
                    <table className="w-full text-left text-xs">
                      <thead className="border-b border-[#222222] bg-[#0d0d0d] font-mono text-[11px] uppercase tracking-wider text-neutral-500">
                        <tr>
                          <th className="px-5 py-3 font-medium">Documento</th>
                          <th className="px-4 py-3 font-medium">Proveedor</th>
                          <th className="px-4 py-3 font-medium">N° Comprobante</th>
                          <th className="px-4 py-3 text-right font-medium">Total</th>
                          <th className="px-4 py-3 font-medium">Estado</th>
                          <th className="px-5 py-3 text-right font-medium">Creado</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-[#1c1c1c]">
                        {filteredDocuments.map((doc) => (
                          <tr
                            key={doc.documentId}
                            onClick={() => handleOpenDocument(doc.documentId)}
                            className="group cursor-pointer transition hover:bg-[#171717]"
                          >
                            <td className="px-5 py-3.5">
                              <div className="font-medium text-neutral-100 group-hover:text-[#3ecf8e]">
                                {doc.fileName}
                              </div>
                              <div className="font-mono text-[10px] text-neutral-600">
                                {doc.documentId}
                              </div>
                            </td>
                            <td className="px-4 py-3.5 text-neutral-300">
                              {doc.invoiceData?.supplierName || '—'}
                            </td>
                            <td className="px-4 py-3.5 font-mono text-neutral-400">
                              {doc.invoiceData?.invoiceNumber || '—'}
                            </td>
                            <td className="px-4 py-3.5 text-right font-mono font-medium tabular-nums text-neutral-100">
                              {doc.invoiceData?.totalAmount != null
                                ? `${doc.invoiceData.currency || ''} ${Number(
                                    doc.invoiceData.totalAmount
                                  ).toFixed(2)}`
                                : '—'}
                            </td>
                            <td className="px-4 py-3.5">
                              <StatusBadge status={doc.status} />
                            </td>
                            <td className="px-5 py-3.5 text-right font-mono text-[11px] text-neutral-500">
                              {doc.createdAt
                                ? new Date(doc.createdAt).toLocaleString('es-PE', {
                                    dateStyle: 'short',
                                    timeStyle: 'short',
                                  })
                                : '—'}
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </div>
            </div>
          </>
        )}
      </main>
    </div>
  );
}
