package com.pedrogm.tdtflow.domain.model

/** Fila de la guía: un canal con lo que emite ahora y lo siguiente. */
data class GuideEntry(
    val channel: Channel,
    val now: Program?,
    val next: Program?,
    /** Programación completa del día, para el detalle del canal. */
    val schedule: List<Program>,
)

/**
 * Cruza los canales de vídeo con su programación y deja solo los que tienen guía,
 * en el orden de [channels]. [nowMs] se recibe para que sea comprobable.
 */
fun buildGuide(
    channels: List<Channel>,
    schedules: Map<String, List<Program>>,
    nowMs: Long,
): List<GuideEntry> =
    channels
        .asSequence()
        .filter { !it.isRadio && it.epgId.isNotBlank() }
        .distinctBy { it.epgId }
        .mapNotNull { channel ->
            val schedule = schedules[channel.epgId].orEmpty()
            if (schedule.isEmpty()) return@mapNotNull null
            val nowIndex = schedule.indexOfFirst { nowMs in it.startTime until it.endTime }
            val next = if (nowIndex >= 0) {
                schedule.getOrNull(nowIndex + 1)
            } else {
                schedule.firstOrNull { it.startTime > nowMs }
            }
            GuideEntry(channel, schedule.getOrNull(nowIndex), next, schedule)
        }
        .toList()
