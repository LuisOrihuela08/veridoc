import { ArrowLeft, ExternalLink, FileText, Trash2 } from 'lucide-react';
import StatusBadge from './StatusBadge';
import InvoiceDetailsForm from './InvoiceDetailsForm';

export default function SplitViewer({
  document,
  onClose,
  onApprove,
  onDelete,
  isApproving,
  isDeleting,
}) {
  if (!document) return null;

  const isPdf =
    document.contentType?.toLowerCase().includes('pdf') ||
    document.fileName?.toLowerCase().endsWith('.pdf');

  return (
    <div className="flex h-full flex-col">
      {/* Barra superior del Workbench (navegación inline sin modal) */}
      <div className="flex flex-wrap items-center justify-between gap-3 border-b border-[#242424] bg-[#0e0e0e] px-5 py-3.5">
        <div className="flex items-center gap-3 min-w-0">
          <button
            type="button"
            onClick={onClose}
            className="inline-flex items-center gap-1.5 rounded-lg border border-[#262626] bg-[#141414] px-2.5 py-1.5 text-xs font-medium text-neutral-300 transition hover:border-[#3ecf8e]/50 hover:text-[#3ecf8e]"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            Documentos
          </button>

          <div className="h-4 w-px bg-[#262626]" />

          <div className="flex items-center gap-2.5 min-w-0">
            <FileText className="h-4 w-4 shrink-0 text-[#3ecf8e]" />
            <h2 className="truncate text-sm font-semibold text-neutral-100">
              {document.fileName}
            </h2>
            <StatusBadge status={document.status} />
          </div>
        </div>

        <div className="flex items-center gap-2">
          <span className="hidden font-mono text-[11px] text-neutral-500 xl:inline">
            {document.documentId}
          </span>

          {document.previewUrl && (
            <a
              href={document.previewUrl}
              target="_blank"
              rel="noreferrer"
              className="inline-flex items-center gap-1.5 rounded-lg border border-[#262626] bg-[#141414] px-3 py-1.5 text-xs font-medium text-neutral-300 transition hover:border-[#3ecf8e]/50 hover:text-[#3ecf8e]"
            >
              <ExternalLink className="h-3.5 w-3.5" />
              Abrir S3
            </a>
          )}

          <button
            type="button"
            onClick={() => onDelete(document.documentId)}
            disabled={isDeleting}
            className="inline-flex items-center gap-1.5 rounded-lg border border-rose-500/30 bg-rose-950/30 px-3 py-1.5 text-xs font-medium text-rose-300 transition hover:bg-rose-950/60 disabled:opacity-50"
          >
            <Trash2 className="h-3.5 w-3.5" />
            Eliminar
          </button>
        </div>
      </div>

      {/* Split Pane */}
      <div className="grid flex-1 grid-cols-1 overflow-hidden lg:grid-cols-2">
        {/* Izquierda: Visor del Documento Original */}
        <div className="flex flex-col border-b border-[#242424] bg-[#0c0c0c] lg:border-b-0 lg:border-r">
          <div className="flex items-center justify-between border-b border-[#1f1f1f] px-4 py-2 font-mono text-[11px] text-neutral-500">
            <span>SOURCE DOCUMENT · S3 PRE-SIGNED (15m)</span>
            <span className="truncate max-w-[240px] text-neutral-600">{document.rawS3Key}</span>
          </div>
          <div className="flex flex-1 items-center justify-center overflow-auto p-4 min-h-[380px]">
            {document.previewUrl ? (
              isPdf ? (
                <iframe
                  src={document.previewUrl}
                  title={document.fileName}
                  className="h-full min-h-[520px] w-full rounded-lg border border-[#242424] bg-white"
                />
              ) : (
                <img
                  src={document.previewUrl}
                  alt={document.fileName}
                  className="max-h-[75vh] max-w-full rounded-lg border border-[#242424] object-contain"
                />
              )
            ) : (
              <p className="text-xs text-neutral-500">Vista previa no disponible.</p>
            )}
          </div>
        </div>

        {/* Derecha: Datos Estructurados + Validación */}
        <div className="overflow-y-auto bg-[#0a0a0a] p-5">
          <InvoiceDetailsForm
            document={document}
            onApprove={onApprove}
            isApproving={isApproving}
          />
        </div>
      </div>
    </div>
  );
}
