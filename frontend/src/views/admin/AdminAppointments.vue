<script setup>
/**
 * 管理员 · 预约管理。
 *
 * 展示全店预约（后端 /appointments/staff 对管理员返回全部），支持：
 * - 按状态筛选（服务端过滤）；
 * - 按「每 3 天一段」的日期段筛选（默认展示全部，避免隐藏待处理单）；
 * - 撤销爽约、修正已完成订单金额。
 *
 * 两段筛选叠加：状态变化会重新拉数据，日期段的选中状态会尽量保留。
 */
import { computed, onMounted, ref } from 'vue'
import DateBlockBar from '../../components/DateBlockBar.vue'
import { useDateBlockSelection } from '../../composables/useDateBlockSelection'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  exemptNoShow,
  listStaffAppointments,
  updateAppointmentTotalAmount
} from '../../api/appointment'

const appointments = ref([])
const loading = ref(false)
const loadError = ref(false)
const statusFilter = ref('ALL')
const actionId = ref(null)
const amountDialogVisible = ref(false)
const amountTarget = ref(null)
const amountValue = ref(null)
const savingAmount = ref(false)

const statusOptions = [
  { label: '全部', value: 'ALL' },
  { label: '待确认', value: 'PENDING' },
  { label: '已确认', value: 'CONFIRMED' },
  { label: '改约中', value: 'RESCHEDULING' },
  { label: '服务中', value: 'IN_SERVICE' },
  { label: '已完成', value: 'COMPLETED' },
  { label: '爽约', value: 'NO_SHOW' },
  { label: '已取消', value: 'CANCELLED' }
]

const statusConfig = {
  PENDING: { label: '待确认', type: 'primary' },
  CONFIRMED: { label: '已确认', type: 'success' },
  RESCHEDULING: { label: '改约中', type: 'warning' },
  REJECTED: { label: '已拒绝', type: 'danger' },
  EXPIRED: { label: '已过期', type: 'info' },
  CANCELLED: { label: '已取消', type: 'info' },
  IN_SERVICE: { label: '服务中', type: 'warning' },
  COMPLETED: { label: '已完成', type: 'info' },
  NO_SHOW: { label: '爽约', type: 'danger' }
}

const dayOf = (row) => String(row.requestedStart || '').slice(0, 10)

// 管理员默认展示全部日期段，避免其他日期的待处理预约被隐藏
const {
  blockKey,
  blocks,
  visible: visibleAppointments,
  pick,
  applyDefault
} = useDateBlockSelection(appointments, dayOf, { autoSelectCurrent: false })

function statusInfo(status) {
  return statusConfig[status] || { label: status || '未知', type: 'info' }
}

function money(value) {
  return value === null || value === undefined ? '未录入' : `¥${Number(value).toFixed(2)}`
}

async function loadAppointments() {
  loading.value = true
  loadError.value = false
  try {
    const status = statusFilter.value === 'ALL' ? '' : statusFilter.value
    const response = await listStaffAppointments({ status })
    appointments.value = response.data.data || []
    applyDefault()
  } catch (error) {
    loadError.value = true
  } finally {
    loading.value = false
  }
}

async function handleExempt(row) {
  try {
    await ElMessageBox.confirm(
      `确认撤销 ${row.customerName} 的爽约标记吗？预约状态仍保留为爽约，结算时不再扣款。`,
      '撤销爽约',
      { type: 'warning', confirmButtonText: '撤销爽约', cancelButtonText: '取消' }
    )
  } catch (error) {
    return
  }
  actionId.value = row.id
  try {
    await exemptNoShow(row.id)
    ElMessage.success('已撤销爽约，结算时不再扣款')
    await loadAppointments()
  } catch (error) {
    // 错误提示由 request.js 统一处理。
  } finally {
    actionId.value = null
  }
}

function openAmountDialog(row) {
  amountTarget.value = row
  amountValue.value = row.totalAmount === null || row.totalAmount === undefined ? null : Number(row.totalAmount)
  amountDialogVisible.value = true
}

async function submitAmount() {
  if (!amountTarget.value) {
    return
  }
  if (amountValue.value === null || amountValue.value < 0) {
    ElMessage.warning('请输入订单金额；如确为零元，请再次确认')
    return
  }
  if (Number(amountValue.value) === 0) {
    try {
      await ElMessageBox.confirm('确认将这笔预约金额保存为 ¥0.00 吗？', '确认零元金额', {
        type: 'warning',
        confirmButtonText: '确认零元',
        cancelButtonText: '返回修改'
      })
    } catch (error) {
      return
    }
  }
  savingAmount.value = true
  try {
    await updateAppointmentTotalAmount(amountTarget.value.id, {
      totalAmount: Number(amountValue.value)
    })
    ElMessage.success('订单金额已修正，请重新生成对应月份的草稿结算')
    amountDialogVisible.value = false
    await loadAppointments()
  } catch (error) {
    // 错误提示由 request.js 统一处理。
  } finally {
    savingAmount.value = false
  }
}

onMounted(loadAppointments)
</script>

<template>
  <section class="admin-appointments-section">
    <div class="section-header">
      <div>
        <h2>预约管理</h2>
        <p>管理员可撤销爽约，或修正已完成预约的订单金额</p>
      </div>
      <div class="header-actions">
        <span class="list-count mono">{{ visibleAppointments.length }} 条</span>
        <el-select v-model="statusFilter" style="width: 140px" @change="loadAppointments">
          <el-option
            v-for="option in statusOptions"
            :key="option.value"
            :label="option.label"
            :value="option.value"
          />
        </el-select>
        <el-button @click="loadAppointments">刷新</el-button>
      </div>
    </div>

    <DateBlockBar
      :blocks="blocks"
      :model-value="blockKey"
      :total="appointments.length"
      @update:model-value="pick"
    />

    <el-card shadow="never">
      <el-table v-loading="loading" :data="visibleAppointments" stripe>
        <el-table-column prop="customerName" label="顾客" width="110" />
        <el-table-column prop="staffName" label="美甲师" width="120" />
        <el-table-column prop="serviceTypeName" label="项目" min-width="120" />
        <el-table-column prop="requestedStart" label="申请时间" width="180" />
        <el-table-column prop="confirmedStart" label="确认时间" width="180" />
        <el-table-column label="金额" width="110">
          <template #default="{ row }">{{ money(row.totalAmount) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="120">
          <template #default="{ row }">
            <el-tag :type="statusInfo(row.status).type">
              {{ statusInfo(row.status).label }}
            </el-tag>
            <el-tag
              v-if="row.status === 'NO_SHOW' && row.noShowExempt === 1"
              type="info"
              size="small"
              class="exempt-tag"
            >
              已豁免
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="row.status === 'NO_SHOW' && row.noShowExempt !== 1"
              link
              type="warning"
              :loading="actionId === row.id"
              @click="handleExempt(row)"
            >
              撤销爽约
            </el-button>
            <el-button
              v-if="row.status === 'COMPLETED'"
              link
              type="primary"
              @click="openAmountDialog(row)"
            >
              修正金额
            </el-button>
            <span
              v-if="row.status !== 'NO_SHOW' && row.status !== 'COMPLETED'"
              class="no-action"
            >
              -
            </span>
          </template>
        </el-table-column>
      </el-table>
      <el-alert
        v-if="loadError"
        title="预约列表加载失败，当前内容未更新。"
        type="error"
        show-icon
        :closable="false"
      >
        <template #default><el-button text type="primary" @click="loadAppointments">重试加载</el-button></template>
      </el-alert>
      <el-empty v-else-if="!loading && visibleAppointments.length === 0" description="这个日期段内没有预约" />
    </el-card>

    <el-dialog v-model="amountDialogVisible" title="修正订单金额" width="420px">
      <el-form label-width="90px">
        <el-form-item label="顾客">
          <span>{{ amountTarget?.customerName }}</span>
        </el-form-item>
        <el-form-item label="订单金额" required>
          <el-input-number v-model="amountValue" :min="0" :precision="2" :step="50" />
        </el-form-item>
        <div class="dialog-tip">
          修正后请重新生成对应月份的草稿结算；已结算快照不会自动变化。
        </div>
      </el-form>
      <template #footer>
        <el-button @click="amountDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingAmount" @click="submitAmount">保存</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<style scoped>
.admin-appointments-section {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.section-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.section-header h2 {
  margin: 0 0 6px;
  color: #303133;
  font-size: 18px;
}

.section-header p {
  margin: 0;
  color: #909399;
  font-size: 13px;
}

.header-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}

.list-count {
  color: var(--ink-4);
  font-size: 10px;
  letter-spacing: 0.12em;
}

.exempt-tag {
  margin-left: 6px;
}

.no-action {
  color: #c0c4cc;
}

.dialog-tip {
  margin-left: 90px;
  color: #909399;
  font-size: 12px;
  line-height: 1.6;
}

@media (max-width: 720px) {
  .section-header {
    flex-direction: column;
  }
}
</style>
