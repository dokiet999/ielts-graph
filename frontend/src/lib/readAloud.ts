import axios from 'axios'
import { errorMessage } from './api'

const ERROR_MESSAGE: Record<string, string> = {
  ASR_UNAVAILABLE: 'Dịch vụ nhận dạng giọng nói đang bận hoặc chưa chạy. Hãy thử lại sau.',
  ASR_TIMEOUT: 'Dịch vụ nhận dạng giọng nói phản hồi quá lâu. Hãy thử lại sau.',
  ASR_BAD_RESPONSE: 'Không chấm được bản ghi này. Hãy thử đọc lại.',
  UNSUPPORTED_AUDIO: 'Định dạng âm thanh không được hỗ trợ.',
  AUDIO_TOO_LARGE: 'Bản ghi quá dài. Mỗi câu chỉ nên đọc trong vài giây.',
  AUDIO_TOO_SHORT: 'Bản ghi trống hoặc quá ngắn. Hãy thử lại.',
}

/** Vietnamese message for a failed read-aloud request (the backend messages are in English). */
export function readAloudErrorMessage(error: unknown): string {
  const code = axios.isAxiosError(error)
    ? (error.response?.data as { code?: string } | undefined)?.code
    : undefined
  return (code && ERROR_MESSAGE[code]) || errorMessage(error)
}
