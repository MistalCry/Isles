import { computed, onScopeDispose, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { mediaApi } from '@/api'
import { resolveErrorMessage } from '@/api/client'
import { MAX_MEDIA_COUNT } from '@/constants/app'
import type { MediaItem } from '@/types/models'

/** One ordered queue per draft. A failed attachment blocks submission until retry or dismissal. */
export function useMediaBatch(used: () => number, append: (item: MediaItem, file: File) => void, locked: () => boolean) {
  const { t } = useI18n()
  const uploading = ref(false)
  const uploadPercent = ref(0)
  const failedUpload = ref(false)
  const pending = computed(() => uploading.value || failedUpload.value)
  let queue: File[] = []
  let generation = 0

  function resetUploads() {
    generation++
    queue = []
    uploading.value = false
    failedUpload.value = false
    uploadPercent.value = 0
  }
  onScopeDispose(resetUploads)

  async function drain() {
    if (uploading.value || locked() || !queue.length) return
    const current = generation
    uploading.value = true
    failedUpload.value = false
    try {
      while (queue.length) {
        if (used() >= MAX_MEDIA_COUNT) {
          ElMessage.warning(t('comment.mediaLimit', { n: MAX_MEDIA_COUNT }))
          queue = []
          break
        }
        const file = queue[0]
        uploadPercent.value = 0
        if (mediaApi.isPreviewUnsupported(file)) ElMessage.info(t('media.heicNoPreview'))
        const result = await mediaApi.uploadMedia(file, (percent) => {
          if (current === generation) uploadPercent.value = percent
        })
        if (current !== generation) return
        append(result, file)
        queue.shift()
      }
    } catch (err) {
      if (current !== generation) return
      failedUpload.value = true
      ElMessage.error(resolveErrorMessage(err, t('comment.mediaUploadFailed')))
    } finally {
      if (current === generation) {
        uploading.value = false
        uploadPercent.value = 0
      }
    }
  }

  async function handleFiles(event: Event) {
    const input = event.target as HTMLInputElement
    const files = Array.from(input.files ?? [])
    input.value = ''
    if (locked() || pending.value || !files.length) return
    const valid = files.filter(file => {
      const error = mediaApi.validateMediaFile(file)
      if (error) ElMessage.warning(error)
      return !error
    })
    const slots = Math.max(0, MAX_MEDIA_COUNT - used())
    if (valid.length > slots) ElMessage.warning(t('comment.mediaLimit', { n: MAX_MEDIA_COUNT }))
    queue = valid.slice(0, slots)
    await drain()
  }
  return { uploading, uploadPercent, failedUpload, pending, resetUploads, handleFiles, retryUpload: drain }
}
