/**
 * Longest search text the API accepts (`SearchInputLimits` in the backend); longer
 * input is rejected with 422 `INVALID_SEARCH`, so search fields stop at this length.
 */
export const SEARCH_MAX_LENGTH = 512
