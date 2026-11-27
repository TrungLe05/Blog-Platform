/** Same limits as the backend's TagNames. */
export const MAX_TAGS = 5;
export const MAX_TAG_LENGTH = 30;

/**
 * The stored spelling of a tag: "Spring Boot" → "spring-boot", "CI/CD" → "ci-cd", "C++" stays "c++".
 * Mirrors Backend `TagNames.normalize` (and the V25 migration); keep them in sync.
 */
export function normalizeTag(raw: string): string {
  return raw
    .trim()
    .toLowerCase()
    .replace(/đ/g, "d")
    .normalize("NFD")
    .replace(/\p{M}+/gu, "")
    .replace(/[\s_/]+/g, "-")
    .replace(/[^a-z0-9+#.-]/g, "")
    .replace(/-{2,}/g, "-")
    .replace(/^[-.]+|[-.]+$/g, "");
}

export const isValidTag = (tag: string) => tag.length > 0 && tag.length <= MAX_TAG_LENGTH;
