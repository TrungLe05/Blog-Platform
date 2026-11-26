export default function SectionHeading({
  icon,
  children,
}: {
  icon?: React.ReactNode;
  children: React.ReactNode;
}) {
  return (
    <h3 className="mb-5 flex items-center gap-2.5 text-[15px] font-semibold">
      {icon && <span className="text-muted-foreground">{icon}</span>}
      {children}
    </h3>
  );
}
