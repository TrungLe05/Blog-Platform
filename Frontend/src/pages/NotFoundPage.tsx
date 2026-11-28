import { Link } from "react-router-dom";
import { useSeo } from "@/shared/lib/seo";

/** Any path the router does not know (audit 28/11 U-1); it used to render an empty page. */
export default function NotFoundPage() {
  useSeo({ title: "Page not found", noindex: true });
  return (
    <main className="flex flex-1 items-center">
      <div className="mx-auto flex max-w-[560px] flex-col items-start gap-3 px-6 py-24">
        <span className="eyebrow">404</span>
        <h1 className="font-serif text-4xl font-bold tracking-tight">This page does not exist</h1>
        <p className="text-[15px] leading-relaxed text-muted-foreground">
          The link may be mistyped, or the page has moved. Try the home page or browse stories instead.
        </p>
        <div className="mt-3 flex flex-wrap gap-2">
          <Link to="/" className="btn btn-primary">
            Back to home
          </Link>
          <Link to="/explore" className="btn btn-outline">
            Explore stories
          </Link>
        </div>
      </div>
    </main>
  );
}
