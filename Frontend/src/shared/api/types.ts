/** Envelope every backend endpoint returns (`ApiResponse<T>` in the Spring app). */
export interface ApiResponse<T> {
  code: number;
  result: T;
  message?: string;
}
