import { AlertTriangle, CheckCircle2, Clock, Loader2, XCircle } from 'lucide-react';

const STATUS_STYLES = {
  PENDING: {
    label: 'Pendiente',
    classes: 'bg-neutral-900 text-neutral-400 border-neutral-800',
    dot: 'bg-neutral-500',
    Icon: Clock,
    spin: false,
  },
  PROCESSING: {
    label: 'Procesando',
    classes: 'bg-[#0d281e] text-[#3ecf8e] border-[#3ecf8e]/30',
    dot: 'bg-[#3ecf8e]',
    Icon: Loader2,
    spin: true,
  },
  VALIDATED: {
    label: 'Validado',
    classes: 'bg-[#0d281e] text-[#3ecf8e] border-[#3ecf8e]/40',
    dot: 'bg-[#3ecf8e]',
    Icon: CheckCircle2,
    spin: false,
  },
  NEEDS_MANUAL_REVIEW: {
    label: 'Revisión Manual',
    classes: 'bg-amber-950/50 text-amber-300 border-amber-500/30',
    dot: 'bg-amber-400',
    Icon: AlertTriangle,
    spin: false,
  },
  FAILED: {
    label: 'Fallido',
    classes: 'bg-rose-950/50 text-rose-300 border-rose-500/30',
    dot: 'bg-rose-400',
    Icon: XCircle,
    spin: false,
  },
};

export default function StatusBadge({ status }) {
  const config = STATUS_STYLES[status] || STATUS_STYLES.PENDING;
  const { Icon } = config;

  return (
    <span
      className={`inline-flex items-center gap-1.5 rounded-md border px-2 py-0.5 font-mono text-[11px] font-medium tracking-tight ${config.classes}`}
    >
      <Icon className={`h-3 w-3 ${config.spin ? 'animate-spin' : ''}`} />
      {config.label}
    </span>
  );
}
