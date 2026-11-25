export type AIFieldType = "title" | "summary" | "content";

export interface CriteriaScoreResult {
  score: number;
  suggestion: string;
}

export interface PrePublishReviewResult {
  readability: CriteriaScoreResult;
  seo: CriteriaScoreResult;
  engagement: CriteriaScoreResult;
  summaryQuality: CriteriaScoreResult;
}
