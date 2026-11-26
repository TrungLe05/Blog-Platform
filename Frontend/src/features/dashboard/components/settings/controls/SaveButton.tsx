import { Loader2 } from "lucide-react";

export default function SaveButton({
  onClick,
  loading,
  label = "Save changes",
}: {
  onClick: () => void;
  loading?: boolean;
  label?: string;
}) {
  return (
    <button type="button" onClick={onClick} disabled={loading} className="btn btn-primary">
      {loading && <Loader2 size={15} className="animate-spin" />}
      {loading ? "Saving…" : label}
    </button>
  );
}
