<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { listStaffs } from '../../api/staff'
import { listSlots } from '../../api/schedule'
import { listServiceTypes } from '../../api/serviceType'
import { createAppointment } from '../../api/appointment'

const emit = defineEmits(['appointment-created'])

// 从档期日历点「预约」进来时带上的日期与美甲师
const props = defineProps({
  initialDate: { type: String, default: '' },
  initialStaffId: { type: Number, default: null }
})

const staffs = ref([])
const selectedStaffId = ref(null)
const selectedDate = ref(formatDate(new Date()))
const slots = ref([])
const loadingStaffs = ref(false)
const loadingSlots = ref(false)
const loadingServices = ref(false)
const submitting = ref(false)
const staffLoadError = ref(false)
const slotLoadError = ref(false)
const serviceLoadError = ref(false)
let slotRequestToken = 0
const serviceTypes = ref([])
const dialogVisible = ref(false)
const selectedSlot = ref(null)
const bookingForm = reactive({
  serviceTypeId: null
})

// 手机视口下弹窗占满宽度，避免 480px 固定宽度横向溢出
const isNarrowViewport = ref(window.innerWidth < 720)
const dialogWidth = computed(() => (isNarrowViewport.value ? '94%' : '480px'))
window.addEventListener('resize', () => {
  isNarrowViewport.value = window.innerWidth < 720
})

const selectedStaff = computed(
  () => staffs.value.find((staff) => staff.staffId === selectedStaffId.value) || null
)
const selectedServiceType = computed(
  () => serviceTypes.value.find((service) => service.id === bookingForm.serviceTypeId) || null
)
const selectedSlotEnd = computed(() => {
  if (!selectedSlot.value || !selectedServiceType.value) {
    return ''
  }
  const start = new Date(selectedSlot.value.slotStart.replace(' ', 'T'))
  if (Number.isNaN(start.getTime())) {
    return ''
  }
  start.setMinutes(start.getMinutes() + selectedServiceType.value.estDurationMax)
  return formatDateTime(start)
})

const statusConfig = {
  AVAILABLE: { label: '可申请', type: 'success' },
  BOOKED: { label: '已预约', type: 'danger' },
  IN_SERVICE: { label: '服务中', type: 'warning' },
  COMPLETED: { label: '已完成', type: 'info' },
  UNAVAILABLE: { label: '不可用', type: 'info' }
}

function formatDate(date) {
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

function formatDateTime(date) {
  const hours = String(date.getHours()).padStart(2, '0')
  const minutes = String(date.getMinutes()).padStart(2, '0')
  return `${formatDate(date)} ${hours}:${minutes}:00`
}

function disabledPastDate(date) {
  const today = new Date()
  today.setHours(0, 0, 0, 0)
  return date.getTime() < today.getTime()
}

function formatSlotTime(value) {
  return value ? value.slice(11, 16) : ''
}

function slotEnd(slot) {
  if (!slot?.slotStart || !selectedServiceType.value) return ''
  const end = new Date(slot.slotStart.replace(' ', 'T'))
  end.setMinutes(end.getMinutes() + selectedServiceType.value.estDurationMax)
  return formatDateTime(end)
}

function statusInfo(status) {
  return statusConfig[status] || { label: status || '未知', type: 'info' }
}

async function loadStaffs() {
  loadingStaffs.value = true
  staffLoadError.value = false
  try {
    const response = await listStaffs()
    staffs.value = response.data.data || []
    if (!selectedStaffId.value && staffs.value.length > 0) {
      selectedStaffId.value = staffs.value[0].staffId
    }
  } catch (error) {
    staffLoadError.value = true
  } finally {
    loadingStaffs.value = false
  }
}

async function loadSlots() {
  const requestToken = ++slotRequestToken
  if (!selectedStaffId.value || !selectedDate.value) {
    slots.value = []
    return
  }

  loadingSlots.value = true
  slotLoadError.value = false
  try {
    if (!selectedServiceType.value) {
      slots.value = []
      return
    }
    const response = await listSlots({
      staffId: selectedStaffId.value,
      date: selectedDate.value,
      durationMinutes: selectedServiceType.value?.estDurationMax
    })
    if (requestToken === slotRequestToken) slots.value = response.data.data || []
  } catch (error) {
    if (requestToken === slotRequestToken) slotLoadError.value = true
  } finally {
    if (requestToken === slotRequestToken) loadingSlots.value = false
  }
}

async function loadServiceTypes() {
  if (loadingServices.value) {
    return
  }
  loadingServices.value = true
  serviceLoadError.value = false
  try {
    const response = await listServiceTypes()
    serviceTypes.value = response.data.data || []
    if (!bookingForm.serviceTypeId && serviceTypes.value.length > 0) {
      bookingForm.serviceTypeId = serviceTypes.value[0].id
    }
  } catch (error) {
    serviceLoadError.value = true
  } finally {
    loadingServices.value = false
  }
}

function handleSlotClick(slot) {
  if (slot.status === 'AVAILABLE') {
    selectedSlot.value = slot
    if (!serviceTypes.value.length) loadServiceTypes()
    dialogVisible.value = true
    return
  }
  if (slot.status === 'BOOKED') {
    ElMessage.info('该时段已被预约')
    return
  }
  ElMessage.info(`该时段当前为${statusInfo(slot.status).label}`)
}

async function submitAppointment() {
  if (!selectedSlot.value || !selectedStaffId.value) {
    return
  }
  if (!bookingForm.serviceTypeId) {
    ElMessage.warning('请选择项目类型')
    return
  }

  submitting.value = true
  try {
    await createAppointment({
      staffId: selectedStaffId.value,
      serviceTypeId: bookingForm.serviceTypeId,
      requestedStart: selectedSlot.value.slotStart
    })
    ElMessage.success('预约申请已提交，等待美甲师确认')
    dialogVisible.value = false
    emit('appointment-created')
  } catch (error) {
    // 保留已选项目和技师，刷新候选时段以便顾客直接重选。
    await loadSlots()
    if (selectedSlot.value && !slots.value.some((slot) => slot.slotStart === selectedSlot.value.slotStart)) {
      ElMessage.info('该时间可能刚被占用，请选择刷新后的时段')
    }
  } finally {
    submitting.value = false
  }
}

watch(
  () => props.initialDate,
  (value) => {
    if (value) {
      selectedDate.value = value
    }
  },
  { immediate: true }
)

watch(
  () => props.initialStaffId,
  (value) => {
    if (value) {
      selectedStaffId.value = value
    }
  },
  { immediate: true }
)

watch([selectedStaffId, selectedDate, () => selectedServiceType.value?.estDurationMax], loadSlots)

onMounted(async () => {
  await Promise.all([loadStaffs(), loadServiceTypes()])
  // 从档期日历带日期进来时，选中值在 setup 阶段就被写入，
  // 上面的 watch 不会触发首次加载，这里补一次。
  await loadSlots()
})
</script>

<template>
  <section class="slot-section">
    <div class="section-header">
      <div>
        <h2>可预约时段</h2>
        <p>选择美甲师和日期后查看当天时间槽</p>
      </div>
    </div>

    <el-card shadow="never">
      <div class="service-first">
        <span>先选服务项目</span>
        <el-select
          v-model="bookingForm.serviceTypeId"
          :loading="loadingServices"
          placeholder="选择后显示可容纳该项目时长的开始时间"
          :disabled="serviceLoadError || !serviceTypes.length"
          style="width: min(100%, 360px)"
        >
          <el-option
            v-for="service in serviceTypes"
            :key="service.id"
            :label="`${service.name}（${service.estDurationMax} 分钟）`"
            :value="service.id"
          />
        </el-select>
        <el-button v-if="serviceLoadError" text type="primary" @click="loadServiceTypes">重试载入项目</el-button>
      </div>
      <div class="filters">
        <el-select
          v-model="selectedStaffId"
          :loading="loadingStaffs"
          placeholder="请选择美甲师"
          style="width: 240px"
        >
          <el-option
            v-for="staff in staffs"
            :key="staff.staffId"
            :label="staff.staffNo ? `${staff.realName}（${staff.staffNo}）` : staff.realName"
            :value="staff.staffId"
          />
        </el-select>

        <el-date-picker
          v-model="selectedDate"
          type="date"
          value-format="YYYY-MM-DD"
          format="YYYY-MM-DD"
          :disabled-date="disabledPastDate"
          placeholder="请选择日期"
          style="width: 180px"
        />
      </div>

      <div v-loading="loadingSlots" class="slot-content">
        <div v-if="selectedStaff" class="selected-staff">
          当前美甲师：{{ selectedStaff.realName }}
        </div>

        <el-alert
          v-if="staffLoadError"
          title="美甲师列表加载失败，请重试。"
          type="error"
          show-icon
          :closable="false"
        >
          <template #default><el-button text type="primary" @click="loadStaffs">重试</el-button></template>
        </el-alert>
        <el-alert
          v-else-if="slotLoadError"
          title="时段加载失败，当前不是空档结果。"
          type="error"
          show-icon
          :closable="false"
        >
          <template #default><el-button text type="primary" @click="loadSlots">重试时段</el-button></template>
        </el-alert>
        <el-row v-else-if="slots.length > 0" :gutter="12">
          <el-col
            v-for="slot in slots"
            :key="slot.id"
            :xs="12"
            :sm="12"
            :md="8"
            :lg="6"
          >
            <div
              class="slot-card"
              :class="{ clickable: slot.status === 'AVAILABLE' }"
              @click="handleSlotClick(slot)"
            >
              <span class="slot-time">{{ formatSlotTime(slot.slotStart) }}</span>
              <span class="slot-end mono">预计 {{ formatSlotTime(slotEnd(slot)) }} 结束</span>
              <el-tag :type="statusInfo(slot.status).type" size="small">
                {{ statusInfo(slot.status).label }}
              </el-tag>
            </div>
          </el-col>
        </el-row>

        <el-empty
          v-else-if="!loadingSlots && !staffLoadError && !slotLoadError"
          :description="selectedServiceType ? `没有可容纳 ${selectedServiceType.estDurationMax} 分钟服务的连续时段，可换日期或美甲师` : '请先选择服务项目'"
        >
          <el-button v-if="selectedServiceType" type="primary" plain @click="loadSlots">重新检查时段</el-button>
        </el-empty>
      </div>
    </el-card>

    <el-dialog v-model="dialogVisible" title="确认预约申请" :width="dialogWidth">
      <el-descriptions :column="1" border>
        <el-descriptions-item label="美甲师">
          {{ selectedStaff?.realName || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="开始时间">
          {{ selectedSlot?.slotStart || '-' }}
        </el-descriptions-item>
        <el-descriptions-item v-if="selectedSlotEnd" label="预计结束时间">
          {{ selectedSlotEnd }}
        </el-descriptions-item>
      </el-descriptions>

      <el-alert
        title="提交后需要美甲师在 24 小时内确认；确认前可在「我的预约」取消。"
        type="info"
        :closable="false"
        show-icon
        class="booking-hint"
      />
      <el-form label-width="90px" class="booking-form">
        <el-form-item label="服务项目">
          {{ selectedServiceType?.name || '未选择' }}
        </el-form-item>
        <el-form-item v-if="selectedServiceType" label="预计时长">
          {{ selectedServiceType.estDurationMax }} 分钟
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitAppointment">
          提交申请
        </el-button>
      </template>
    </el-dialog>
  </section>
</template>

<style scoped>
.slot-section {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.section-header h2 {
  margin: 0 0 6px;
  font-size: 18px;
  color: #303133;
}

.section-header p {
  margin: 0;
  color: #909399;
  font-size: 13px;
}

.service-first {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
  margin-bottom: 18px;
}

.service-first > span {
  color: #606266;
  font-size: 13px;
  font-weight: 600;
}

.booking-hint {
  margin-top: 16px;
}

.filters {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-bottom: 16px;
}

.slot-content {
  min-height: 160px;
}

.selected-staff {
  margin-bottom: 14px;
  color: #606266;
  font-size: 13px;
}

.slot-card {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 4px;
  margin-bottom: 12px;
  padding: 12px 14px;
  border: 1px solid #ebeef5;
  border-radius: 8px;
  background: #ffffff;
  transition: border-color 0.2s, box-shadow 0.2s;
}

.slot-card.clickable {
  cursor: pointer;
}

.slot-card.clickable:hover {
  border-color: #67c23a;
  box-shadow: 0 2px 10px rgba(103, 194, 58, 0.15);
}

/* 手机宫格：主时间加大，次要信息缩小，保证触达热区 ≥ 44px */
.slot-time {
  color: #303133;
  font-size: 17px;
  font-weight: 600;
}

.slot-end {
  color: #909399;
  font-size: 11px;
}

.booking-form {
  margin-top: 20px;
}
</style>
