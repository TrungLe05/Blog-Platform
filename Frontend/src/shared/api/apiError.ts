type ErrorShape = {
  response?: { status?: number; data?: { code?: number; message?: string }; headers?: Record<string, string> };
};

function responseOf(error: unknown) {
  return typeof error === "object" && error !== null && "response" in error
    ? (error as ErrorShape).response
    : undefined;
}

export function extractApiError(error: unknown): string {
  const res = responseOf(error);
  if (res?.status === 429) return tooManyRequestsMessage(error);
  if (res?.data?.message) return res.data.message;
  return "An unexpected error occurred";
}

/** The backend's ErrorCode number (`code` in the body), e.g. 2013 = EMAIL_NOT_VERIFIED. */
export function apiErrorCode(error: unknown): number | undefined {
  return responseOf(error)?.data?.code;
}

export function apiErrorStatus(error: unknown): number | undefined {
  return responseOf(error)?.status;
}

/** 429 from the auth rate limits (audit 28/11 S-2), using the Retry-After header when present. */
export function tooManyRequestsMessage(error: unknown): string {
  const seconds = Number(responseOf(error)?.headers?.["retry-after"]);
  if (!Number.isFinite(seconds) || seconds <= 0) return "Too many attempts. Please try again later.";
  const minutes = Math.ceil(seconds / 60);
  return minutes <= 1
    ? "Too many attempts. Please try again in a minute."
    : `Too many attempts. Please try again in ${minutes} minutes.`;
}
