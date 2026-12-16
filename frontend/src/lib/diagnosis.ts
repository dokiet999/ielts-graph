import axios from 'axios'
import { formatBand } from './band'
import type { BottleneckCause, Diagnosis } from './types'

export const CAUSE_LABEL: Record<BottleneckCause, string> = {
  ERRORS: 'Do lỗi',
  RANGE: 'Thiếu yêu cầu của band kế tiếp',
}

export const CAUSE_TONE: Record<BottleneckCause, 'danger' | 'warning'> = {
  ERRORS: 'danger',
  RANGE: 'warning',
}

/** Title of the diagnosis: why the target is missed, or what the next band needs. */
export function diagnosisHeading(d: Pick<Diagnosis, 'status' | 'aimBand'>): string {
  if (d.status === 'BELOW_TARGET') return 'Vì sao chưa đạt band mục tiêu'
  if (d.status === 'TOP_BAND' || d.aimBand === null) return 'Chẩn đoán bài làm'
  return `Để lên band ${formatBand(d.aimBand)}`
}

/** A failed diagnosis request: the Knowledge Graph being down is the usual cause. */
export function diagnosisErrorMessage(error: unknown): string {
  if (axios.isAxiosError(error)) {
    const code = (error.response?.data as { code?: string } | undefined)?.code
    if (code === 'KG_UNAVAILABLE' || error.response?.status === 503) {
      return 'Knowledge Graph đang tạm thời không khả dụng nên chưa chẩn đoán được bài này. Điểm và nhận xét của bài không bị ảnh hưởng.'
    }
  }
  return 'Chưa tải được phần chẩn đoán.'
}
