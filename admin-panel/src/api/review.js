import request from '@/utils/request'

// 评价管理API

/**
 * 获取评价列表
 */
export function getReviewList(params) {
  return request({
    url: '/api/admin/review/list',
    method: 'get',
    params
  })
}

/**
 * 获取评价详情
 */
export function getReviewDetail(id) {
  return request({
    url: `/api/admin/review/${id}`,
    method: 'get'
  })
}

/**
 * 获取评价统计
 */
export function getReviewStatistics() {
  return request({
    url: '/api/admin/review/statistics',
    method: 'get'
  })
}

/**
 * 更新评价状态
 */
export function updateReviewStatus(id, data) {
  return request({
    url: `/api/admin/review/${id}/status`,
    method: 'put',
    data
  })
}

/**
 * 置顶/取消置顶评价
 */
export function toggleReviewTop(id, data) {
  return request({
    url: `/api/admin/review/${id}/top`,
    method: 'put',
    data
  })
}

/**
 * 删除评价
 */
export function deleteReview(id) {
  return request({
    url: `/api/admin/review/${id}`,
    method: 'delete'
  })
}

/**
 * 批量删除评价
 */
export function batchDeleteReviews(data) {
  return request({
    url: '/api/admin/review/batch',
    method: 'delete',
    data
  })
}
