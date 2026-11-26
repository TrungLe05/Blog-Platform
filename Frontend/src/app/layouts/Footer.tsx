import { Link } from "react-router-dom";
import Logo from "@/shared/components/common/Logo";

const footerLinks = [
  { label: "Explore", href: "/explore" },
  { label: "Write", href: "/dashboard" },
  { label: "Messages", href: "/messages" },
];

function Footer() {
  return (
    <footer className="mt-auto border-t border-border">
      <div className="mx-auto flex max-w-[1336px] flex-col gap-4 px-6 py-8 sm:flex-row sm:items-center sm:justify-between">
        <div className="flex items-center gap-4">
          <Logo className="text-xl" />
          <span className="text-sm text-muted-foreground">Technical writing, with an editor that helps.</span>
        </div>
        <nav aria-label="Footer" className="flex flex-wrap items-center gap-x-6 gap-y-2 text-sm text-muted-foreground">
          {footerLinks.map((link) => (
            <Link key={link.label} to={link.href} className="transition-colors hover:text-foreground">
              {link.label}
            </Link>
          ))}
          <span>© {new Date().getFullYear()} BlogAI</span>
        </nav>
      </div>
    </footer>
  );
}

export default Footer;
