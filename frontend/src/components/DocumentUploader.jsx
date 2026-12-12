import { useRef, useState } from 'react';
import { Loader2, Upload } from 'lucide-react';
import { uploadDocument } from '../api/documentsApi';

const ALLOWED_EXTENSIONS = ['.pdf', '.png', '.jpg', '.jpeg'];
const MAX_SIZE_BYTES = 10 * 1024 * 1024; // 10 MB (límite de Amazon Textract AnalyzeExpense)

export default function DocumentUploader({ onUploaded }) {
  const fileInputRef = useRef(null);
  const [isDragging, setIsDragging] = useState(false);
  const [uploadProgress, setUploadProgress] = useState(null); // { current, total }
  const [error, setError] = useState('');

  const isUploading = uploadProgress !== null;

  async function processFiles(fileList) {
    const files = Array.from(fileList || []);
    if (files.length === 0) return;

    setError('');
    const validFiles = [];
    const rejected = [];

    for (const file of files) {
      const lower = file.name.toLowerCase();
      const isValidExt = ALLOWED_EXTENSIONS.some((ext) => lower.endsWith(ext));
      if (!isValidExt) {
        rejected.push(`${file.name} (formato no soportado)`);
      } else if (file.size > MAX_SIZE_BYTES) {
        rejected.push(`${file.name} (supera 10 MB)`);
      } else {
        validFiles.push(file);
      }
    }

    if (validFiles.length === 0) {
      setError(`Archivos rechazados: ${rejected.join(', ')}`);
      return;
    }

    const uploadedIds = [];
    const failedUploads = [...rejected];

    try {
      for (let i = 0; i < validFiles.length; i++) {
        setUploadProgress({ current: i + 1, total: validFiles.length });
        try {
          const { documentId } = await uploadDocument(validFiles[i]);
          uploadedIds.push(documentId);
        } catch (err) {
          failedUploads.push(`${validFiles[i].name} (${err.message})`);
        }
      }

      if (failedUploads.length > 0) {
        setError(`Algunos archivos fallaron: ${failedUploads.join('; ')}`);
      }

      if (uploadedIds.length > 0 && onUploaded) {
        await onUploaded(uploadedIds);
      }
    } finally {
      setUploadProgress(null);
      if (fileInputRef.current) {
        fileInputRef.current.value = '';
      }
    }
  }

  function handleDrop(event) {
    event.preventDefault();
    setIsDragging(false);
    processFiles(event.dataTransfer.files);
  }

  return (
    <div className="space-y-2.5">
      <div
        onDragOver={(e) => {
          e.preventDefault();
          setIsDragging(true);
        }}
        onDragLeave={() => setIsDragging(false)}
        onDrop={handleDrop}
        onClick={() => !isUploading && fileInputRef.current?.click()}
        className={`group cursor-pointer rounded-xl border border-dashed p-4 transition-all ${
          isDragging
            ? 'border-[#3ecf8e] bg-[#0d281e]/70'
            : 'border-[#2a2a2a] bg-[#141414] hover:border-[#3ecf8e]/60 hover:bg-[#171717]'
        } ${isUploading ? 'pointer-events-none opacity-75' : ''}`}
      >
        <input
          ref={fileInputRef}
          type="file"
          multiple
          accept=".pdf,.png,.jpg,.jpeg"
          onChange={(e) => processFiles(e.target.files)}
          className="hidden"
        />

        <div className="flex items-center gap-3">
          <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-[#3ecf8e]/15 text-[#3ecf8e] transition group-hover:bg-[#3ecf8e]/25">
            {isUploading ? (
              <Loader2 className="h-4 w-4 animate-spin" />
            ) : (
              <Upload className="h-4 w-4" />
            )}
          </div>
          <div className="min-w-0">
            <p className="text-xs font-semibold text-neutral-100">
              {isUploading
                ? `Subiendo ${uploadProgress.current}/${uploadProgress.total} a S3...`
                : 'Cargar comprobantes'}
            </p>
            <p className="truncate text-[11px] text-neutral-500">
              Uno o varios PDF, PNG, JPG · máx. 10 MB
            </p>
          </div>
        </div>

        <div className="mt-3 w-full rounded-lg bg-[#3ecf8e] py-1.5 text-center text-xs font-semibold text-[#0a0a0a] transition group-hover:bg-[#34b27b]">
          {isUploading
            ? `Procesando (${uploadProgress.current}/${uploadProgress.total})...`
            : 'Seleccionar o arrastrar lote'}
        </div>
      </div>

      {error && (
        <div className="rounded-lg border border-rose-500/30 bg-rose-950/40 px-3 py-2 text-[11px] text-rose-300">
          {error}
        </div>
      )}
    </div>
  );
}
