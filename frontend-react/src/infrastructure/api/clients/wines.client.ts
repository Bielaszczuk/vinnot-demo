import { winesAiClient } from './wines.ai.client'
import { winesCoreClient } from './wines.core.client'
import { winesReviewsClient } from './wines.reviews.client'

export const winesClient = {
  ...winesCoreClient,
  ...winesReviewsClient,
  ...winesAiClient,
}

export default winesClient
