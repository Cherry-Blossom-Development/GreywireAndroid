package com.cherryblossomdev.greywire.data

import com.cherryblossomdev.greywire.network.AddCollaboratorRequest
import com.cherryblossomdev.greywire.network.CollaboratorResponse
import com.cherryblossomdev.greywire.network.CollaboratorRole
import com.cherryblossomdev.greywire.network.Lyric
import com.cherryblossomdev.greywire.network.LyricOrderItem
import com.cherryblossomdev.greywire.network.LyricRequest
import com.cherryblossomdev.greywire.network.LyricResponse
import com.cherryblossomdev.greywire.network.LyricSection
import com.cherryblossomdev.greywire.network.LyricStatus
import com.cherryblossomdev.greywire.network.LyricsApiService
import com.cherryblossomdev.greywire.network.LyricsResponse
import com.cherryblossomdev.greywire.network.MessageResponse
import com.cherryblossomdev.greywire.network.ReorderLyricsRequest
import com.cherryblossomdev.greywire.network.SongDetailResponse
import com.cherryblossomdev.greywire.network.SongRequest
import com.cherryblossomdev.greywire.network.SongResponse
import com.cherryblossomdev.greywire.network.SongStatus
import com.cherryblossomdev.greywire.network.SongVisibility
import com.cherryblossomdev.greywire.network.SongsResponse

/** What the song form edits. Blank text fields are saved as none. */
data class SongDraft(
    val title: String,
    val description: String = "",
    val genre: String = "",
    val status: SongStatus = SongStatus.IDEA,
    val visibility: SongVisibility = SongVisibility.PRIVATE,
    /** "yyyy-MM-dd", or null for none. */
    val songDate: String? = null
) {
    fun toRequest() = SongRequest(
        title = title.trim(),
        description = description.trim().ifEmpty { null },
        genre = genre.trim().ifEmpty { null },
        status = status.value,
        visibility = visibility.value,
        songDate = songDate
    )
}

/** What the lyric and idea forms edit. Blank text fields are saved as none. */
data class LyricDraft(
    val content: String,
    val title: String = "",
    val section: LyricSection = LyricSection.IDEA,
    val mood: String = "",
    val notes: String = "",
    val status: LyricStatus = LyricStatus.DRAFT,
    /** Null on an edit keeps the current order. */
    val sectionOrder: Int? = null
) {
    fun toRequest(songId: Int?) = LyricRequest(
        content = content.trim(),
        songId = songId,
        title = title.trim().ifEmpty { null },
        sectionType = section.value,
        sectionOrder = sectionOrder,
        mood = mood.trim().ifEmpty { null },
        notes = notes.trim().ifEmpty { null },
        status = status.value
    )

    companion object {
        /** A draft holding a lyric's current values, to edit it. */
        fun of(lyric: Lyric) = LyricDraft(
            content = lyric.content,
            title = lyric.title.orEmpty(),
            section = lyric.section,
            mood = lyric.mood.orEmpty(),
            notes = lyric.notes.orEmpty(),
            status = lyric.lyricStatus
        )
    }
}

/** Lyric Lab (roadmap 3.1): songs, their lyrics and collaborators, and standalone ideas. */
class LyricsRepository(
    private val api: LyricsApiService,
    private val tokenManager: TokenManager
) {
    // ─── Songs ───

    suspend fun getSongs(): AuthResult<SongsResponse> =
        authedCall(tokenManager, "Couldn't load your songs") { api.getSongs(it) }

    suspend fun getSong(songId: Int): AuthResult<SongDetailResponse> =
        authedCall(tokenManager, "Couldn't load the song") { api.getSong(it, songId) }

    suspend fun createSong(draft: SongDraft): AuthResult<SongResponse> =
        authedCall(tokenManager, "Couldn't create the song") { api.createSong(it, draft.toRequest()) }

    /** Sends every field: the backend replaces them all. */
    suspend fun updateSong(songId: Int, draft: SongDraft): AuthResult<SongResponse> =
        authedCall(tokenManager, "Couldn't save the song") { api.updateSong(it, songId, draft.toRequest()) }

    suspend fun deleteSong(songId: Int): AuthResult<MessageResponse> =
        authedCall(tokenManager, "Couldn't delete the song") { api.deleteSong(it, songId) }

    // ─── Collaborators ───

    /** Adds by @handle (with or without the @); an existing collaborator gets the new role. */
    suspend fun addCollaborator(songId: Int, handle: String, role: CollaboratorRole): AuthResult<CollaboratorResponse> =
        authedCall(tokenManager, "Couldn't add the collaborator") {
            api.addCollaborator(it, songId, AddCollaboratorRequest(handle.trim().removePrefix("@"), role.value))
        }

    suspend fun removeCollaborator(songId: Int, userId: Int): AuthResult<MessageResponse> =
        authedCall(tokenManager, "Couldn't remove the collaborator") { api.removeCollaborator(it, songId, userId) }

    /** Saves the order of [lyricIds]: the first gets section order 1. */
    suspend fun reorderLyrics(songId: Int, lyricIds: List<Int>): AuthResult<MessageResponse> =
        authedCall(tokenManager, "Couldn't save the order") {
            api.reorderLyrics(it, songId, ReorderLyricsRequest(lyricIds.mapIndexed { i, id -> LyricOrderItem(id, i + 1) }))
        }

    // ─── Lyrics and ideas ───

    /** The user's ideas (lyrics in no song). */
    suspend fun getIdeas(): AuthResult<LyricsResponse> =
        authedCall(tokenManager, "Couldn't load your ideas") { api.getStandaloneLyrics(it) }

    suspend fun getLyric(lyricId: Int): AuthResult<LyricResponse> =
        authedCall(tokenManager, "Couldn't load the lyric") { api.getLyric(it, lyricId) }

    /** A lyric in [songId], or a standalone idea when it's null. */
    suspend fun createLyric(songId: Int?, draft: LyricDraft): AuthResult<LyricResponse> =
        authedCall(tokenManager, "Couldn't save the lyric") { api.createLyric(it, draft.toRequest(songId)) }

    /**
     * Sends every field (the backend replaces them). A null [moveToSongId]
     * keeps the lyric where it is; a song id moves it there.
     */
    suspend fun updateLyric(lyricId: Int, draft: LyricDraft, moveToSongId: Int? = null): AuthResult<LyricResponse> =
        authedCall(tokenManager, "Couldn't save the lyric") { api.updateLyric(it, lyricId, draft.toRequest(moveToSongId)) }

    suspend fun deleteLyric(lyricId: Int): AuthResult<MessageResponse> =
        authedCall(tokenManager, "Couldn't delete the lyric") { api.deleteLyric(it, lyricId) }

    /**
     * The second half of Promote to Song (after [createSong]): moves [idea]
     * into the new song, keeping its text and details, as iOS does.
     */
    suspend fun moveIdeaToSong(idea: Lyric, songId: Int): AuthResult<LyricResponse> =
        authedCall(tokenManager, "Couldn't move the idea into the song") {
            api.updateLyric(it, idea.id, LyricDraft.of(idea).toRequest(songId))
        }
}
