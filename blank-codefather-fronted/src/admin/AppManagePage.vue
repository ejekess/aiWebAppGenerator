<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { message } from 'ant-design-vue'
import { adminDeleteApp, adminListAppByPage, adminUpdateApp } from '@/api/appController'
import {
  APP_CODE_GEN_TYPE_OPTIONS,
  APP_DEFAULT_COVER,
  APP_PRIORITY,
  APP_PRIORITY_OPTIONS,
  getCodeGenTypeLabel,
  getPriorityLabel,
} from '@/constants/appMeta'

const columns = [
  {
    title: 'ID',
    dataIndex: 'id',
    key: 'id',
  },
  {
    title: '应用名称',
    dataIndex: 'appName',
    key: 'appName',
  },
  {
    title: '封面',
    dataIndex: 'cover',
    key: 'cover',
  },
  {
    title: '代码类型',
    dataIndex: 'codeGenType',
    key: 'codeGenType',
  },
  {
    title: '应用类型',
    dataIndex: 'priority',
    key: 'priority',
  },
  {
    title: '创建用户',
    dataIndex: 'userId',
    key: 'userId',
  },
  {
    title: '创建时间',
    dataIndex: 'createTime',
    key: 'createTime',
  },
  {
    title: '操作',
    key: 'action',
  },
]

const data = ref<API.AppVO[]>([])
const loading = ref(false)
const total = ref(0)
const searchParams = ref<API.AppQueryRequest>({
  pageNum: 1,
  pageSize: 10,
  appName: '',
  codeGenType: undefined,
  userId: undefined,
  priority: undefined,
})

const fetchData = async () => {
  loading.value = true
  try {
    const params: API.AppQueryRequest = {
      pageNum: searchParams.value.pageNum ?? 1,
      pageSize: searchParams.value.pageSize ?? 10,
      appName: searchParams.value.appName?.trim() || undefined,
      codeGenType: searchParams.value.codeGenType || undefined,
      userId: searchParams.value.userId?.trim() || undefined,
      priority: searchParams.value.priority ?? undefined,
    }
    const res = await adminListAppByPage(params)
    if (res.data.code === 0 && res.data.data) {
      data.value = res.data.data.records ?? []
      total.value = res.data.data.totalRow ?? 0
    } else {
      message.error(res.data.message || '获取应用列表失败')
    }
  } catch {
    message.error('获取应用列表失败，请检查接口地址和登录权限')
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

const openEditPage = (id?: string) => {
  if (!id) {
    return
  }
  window.open(`/app/edit/${id}`, '_blank')
}

const doDelete = async (id?: string) => {
  if (!id) {
    return
  }
  const res = await adminDeleteApp({ id })
  if (res.data.code === 0) {
    message.success('删除成功')
    fetchData()
    return
  }
  message.error(res.data.message || '删除失败')
}

const markAsGood = async (record: API.AppVO) => {
  if (!record.id) {
    return
  }
  const nextPriority = record.priority === APP_PRIORITY.FEATURED ? APP_PRIORITY.NORMAL : APP_PRIORITY.FEATURED
  const res = await adminUpdateApp({
    id: record.id,
    appName: record.appName,
    cover: record.cover,
    priority: nextPriority,
  })
  if (res.data.code === 0) {
    message.success(nextPriority === APP_PRIORITY.FEATURED ? '已设为精选' : '已取消精选')
    fetchData()
    return
  }
  message.error(res.data.message || '操作失败')
}
</script>

<template>
  <div class="app-manage-page">
    <a-form layout="inline" :model="searchParams" @finish="doSearch" class="search-form">
      <a-form-item label="应用名">
        <a-input v-model:value="searchParams.appName" placeholder="输入应用名" allow-clear />
      </a-form-item>
      <a-form-item label="代码类型">
        <a-select
          v-model:value="searchParams.codeGenType"
          placeholder="选择代码类型"
          allow-clear
          :options="APP_CODE_GEN_TYPE_OPTIONS"
          style="width: 170px"
        />
      </a-form-item>
      <a-form-item label="用户 ID">
        <a-input v-model:value="searchParams.userId" placeholder="输入用户 ID" allow-clear />
      </a-form-item>
      <a-form-item label="应用类型">
        <a-select
          v-model:value="searchParams.priority"
          placeholder="选择应用类型"
          allow-clear
          :options="APP_PRIORITY_OPTIONS"
          style="width: 170px"
        />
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
        <template v-if="column.dataIndex === 'cover'">
          <a-image :src="record.cover || APP_DEFAULT_COVER" :width="80" :height="48" />
        </template>
        <template v-else-if="column.dataIndex === 'priority'">
          <a-tag
            :color="record.priority === APP_PRIORITY.FEATURED ? 'processing' : 'default'"
            class="good-tag"
          >
            {{ getPriorityLabel(record.priority) }}
          </a-tag>
        </template>
        <template v-else-if="column.dataIndex === 'codeGenType'">
          <a-tag>{{ getCodeGenTypeLabel(record.codeGenType) }}</a-tag>
        </template>
        <template v-else-if="column.dataIndex === 'userId'">
          <a :href="`/admin/userManage?userId=${record.userId || ''}`" target="_blank">
            {{ record.user?.userName || record.userId || '-' }}
          </a>
        </template>
        <template v-else-if="column.key === 'action'">
          <a-space>
            <a-button type="link" @click="openEditPage(record.id)">编辑</a-button>
            <a-button type="link" @click="markAsGood(record)">
              {{ record.priority === APP_PRIORITY.FEATURED ? '取消精选' : '设为精选' }}
            </a-button>
            <a-popconfirm
              title="确定删除该应用吗？"
              ok-text="确定"
              cancel-text="取消"
              @confirm="doDelete(record.id)"
            >
              <a-button type="link" danger>删除</a-button>
            </a-popconfirm>
          </a-space>
        </template>
      </template>
    </a-table>
  </div>
</template>

<style scoped>
.app-manage-page {
  padding: 24px;
  background: #fff;
  border-radius: 8px;
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.05);
  margin: 24px;
}

.search-form {
  margin-bottom: 24px;
}

.good-tag {
  border-radius: 999px;
  padding: 1px 10px;
  font-weight: 600;
}
</style>
