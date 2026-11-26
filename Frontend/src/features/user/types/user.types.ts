export interface User {
  id: string;
  email: string;
  fullName: string;
  avatarUrl: string;
  role: "USER" | "ADMIN";
  following?: boolean;
}