// @ts-ignore
/* eslint-disable */
import request from '@/axios/request'

export async function listConversationTurnByPageForAdmin(
  body: API.ConversationTurnQueryRequest,
  options?: { [key: string]: any },
) {
  return request<API.BaseResponsePageConversationTurnVO>('/conversationTurn/admin/list/page/vo', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
    },
    data: body,
    ...(options || {}),
  })
}

export async function listConversationTurnByPage(
  params: API.listConversationTurnByPageParams,
  options?: { [key: string]: any },
) {
  const { appId: param0, ...queryParams } = params
  return request<API.BaseResponsePageConversationTurnVO>(`/conversationTurn/app/${param0}`, {
    method: 'GET',
    params: {
      pageSize: '10',
      ...queryParams,
    },
    ...(options || {}),
  })
}
