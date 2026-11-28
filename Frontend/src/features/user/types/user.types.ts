/** What the API shows about other people: no email or role (audit 28/11 S-1). */
export interface PublicUser {
  id: string;
  fullName: string;
  avatarUrl: string;
  following?: boolean;
}

/** The signed-in user, from /auth/me. */
export interface User extends PublicUser {
  email: string;
  role: "USER" | "ADMIN";
  /** Set by an admin (docs/admin-roadmap.md §1.1); WARNED shows a banner with the reason. */
  status?: "ACTIVE" | "WARNED" | "SUSPENDED";
  statusReason?: string | null;
  suspendedUntil?: string | null;
}
