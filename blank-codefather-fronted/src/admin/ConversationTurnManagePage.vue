<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { message } from 'ant-design-vue'
import { listConversationTurnByPageForAdmin } from '@/api/conversationTurnController'

const columns = [
  {
    title: 'ID',
    dataIndex: 'id',
    key: 'id',
  },
  {
    title: '应用 ID',
    dataIndex: 'appId',
    key: 'appId',
  },
  {
    title: '消息类型',
    dataIndex: 'messageType',
    key: 'messageType',
  },
  {
    title: '消息内容',
    dataIndex: 'plainText',
    key: 'plainText',
    ellipsis: true,
  },
  {
    title: '用户 ID',
    dataIndex: 'userId',
    key: 'userId',
  },
  {
    title: '创建时间',
    dataIndex: 'createdAt',
    key: 'createdAt',
  },
]

const data = ref<API.ConversationTurnVO[]>([])
const loading = ref(false)
const total = ref(0)
const searchParams = ref<API.ConversationTurnQueryRequest>({
  pageNum: 1,
  pageSize: 10,
  appId: undefined,
  messageType: undefined,
  userId: undefined,
})

const fetchData = async () => {
  loading.value = true
  try {
    const params: API.ConversationTurnQueryRequest = {
      pageNum: searchParams.value.pageNum ?? 1,
      pageSize: searchParams.value.pageSize ?? 10,
      appId: searchParams.value.appId?.trim() || undefined,
      messageType: searchParams.value.messageType?.trim() || undefined,
      userId: searchParams.value.userId?.trim() || undefined,
    }
    const res = await listConversationTurnByPageForAdmin(params)
    if (res.data.code === 0 && res.data.data) {
      data.value = res.data.data.records ?? []
      total.value = res.data.data.totalRow ?? 0
    } else {
      message.error(res.data.message || '获取对话记录失败')
    }
  } catch {
    message.error('获取对话记录失败，请检查接口地址和登录权限')
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  fetchData()
})

const doSearch = () => {
  searchParams.value.pageNum = 1
  fetchData()
}

const handleTableChange = (pagination: any) => {
  searchParams.value.pageNum = pagination.current
  searchParams.value.pageSize = pagination.pageSize
  fetchData()
}
</script>

<template>
  <div class="conversation-turn-manage-page">
    <a-form layout="inline" :model="searchParams" @finish="doSearch" class="search-form">
      <a-form-item label="应用 ID">
        <a-input v-model:value="searchParams.appId" placeholder="输入应用 ID" allow-clear />
      </a-form-item>
      <a-form-item label="消息类型">
        <a-select
          v-model:value="searchParams.messageType"
          placeholder="选择消息类型"
          allow-clear
          :options="[
            { label: '用户 (user)', value: 'user' },
            { label: 'AI (assistant)', value: 'assistant' },
          ]"
          style="width: 170px"
        />
      </a-form-item>
      <a-form-item label="用户 ID">
        <a-input v-model:value="searchParams.userId" placeholder="输入用户 ID" allow-clear />
      </a-form-item>
      <a-form-item>
        <a-button type="primary" html-type="submit">搜索</a-button>
      </a-form-item>
    </a-form>

    <a-table
      :columns="columns"
      :data-source="data"
      row-key="id"
      :loading="loading"
      :pagination="{
        current: searchParams.pageNum,
        pageSize: searchParams.pageSize,
        total,
        showSizeChanger: true,
      }"
      @change="handleTableChange"
      class="data-table"
    >
      <template #bodyCell="{ column, record }">
        <template v-if="column.dataIndex === 'messageType'">
          <a-tag :color="record.role === 'user' ? 'blue' : 'green'">
            {{ record.role === 'user' ? 'User' : 'Assistant' }}
          </a-tag>
        </template>
        <template v-else-if="column.dataIndex === 'appId'">
          <a :href="`/app/chat/${record.appId || ''}`" target="_blank">
            {{ record.appId || '-' }}
          </a>
        </template>
        <template v-else-if="column.dataIndex === 'userId'">
          <a :href="`/admin/userManage?userId=${record.userId || ''}`" target="_blank">
            {{ record.userId || '-' }}
          </a>
        </template>
      </template>
    </a-table>
  </div>
</template>

<style scoped>
.conversation-turn-manage-page {
  padding: 24px;
  background: #fff;
  border-radius: 8px;
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.05);
  margin: 24px;
}

.search-form {
  margin-bottom: 24px;
}
</style>
