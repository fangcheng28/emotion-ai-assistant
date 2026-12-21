import request from './request'

export function getEmotionStatsApi(days = 7) {
  return request.get('/emotions/stats', { params: { days } })
}
