package com.cherryblossomdev.greywire.network

import com.google.gson.annotations.SerializedName
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

// Lyric Lab endpoints (Breakroom/backend/routes/lyrics.js, roadmap 3.1).
// Songs and lyrics are shared between Prosaurus and Greywire (decided
// 2026-11-17), so there's no X-Site filtering here.
//
// Both PUTs replace every field (a missing one is cleared or reset to its
// default), so updates send the whole form, not just what changed.

/** A song's progress, in the order the pickers show it. */
enum class SongStatus(val value: String, val label: String) {
    IDEA("idea", "Idea"),
    WRITING("writing", "Writing"),
    COMPLETE("complete", "Complete"),
    RECORDED("recorded", "Recorded"),
    RELEASED("released", "Released");

    companion object {
        fun from(value: String?): SongStatus = entries.firstOrNull { it.value == value } ?: IDEA
    }
}

/** Who can see a song. */
enum class SongVisibility(val value: String, val label: String) {
    PRIVATE("private", "Private"),
    COLLABORATORS("collaborators", "Collaborators"),
    PUBLIC("public", "Public");

    companion object {
        fun from(value: String?): SongVisibility = entries.firstOrNull { it.value == value } ?: PRIVATE
    }
}

/** A lyric's part of a song, in song order (Idea and Other last). */
enum class LyricSection(val value: String, val label: String) {
    INTRO("intro", "Intro"),
    VERSE("verse", "Verse"),
    PRE_CHORUS("pre-chorus", "Pre-Chorus"),
    CHORUS("chorus", "Chorus"),
    BRIDGE("bridge", "Bridge"),
    HOOK("hook", "Hook"),
    OUTRO("outro", "Outro"),
    IDEA("idea", "Idea"),
    OTHER("other", "Other");

    companion object {
        fun from(value: String?): LyricSection = entries.firstOrNull { it.value == value } ?: IDEA
    }
}

enum class LyricStatus(val value: String, val label: String) {
    DRAFT("draft", "Draft"),
    IN_PROGRESS("in-progress", "In Progress"),
    COMPLETE("complete", "Complete"),
    ARCHIVED("archived", "Archived");

    companion object {
        fun from(value: String?): LyricStatus = entries.firstOrNull { it.value == value } ?: DRAFT
    }
}

/** A collaborator's access to a song. Owners are not collaborators. */
enum class CollaboratorRole(val value: String, val label: String) {
    VIEWER("viewer", "Viewer"),
    EDITOR("editor", "Editor");

    companion object {
        fun from(value: String?): CollaboratorRole = entries.firstOrNull { it.value == value } ?: VIEWER
    }
}

data class Song(
    val id: Int,
    @SerializedName("user_id") val userId: Int? = null,
    val title: String,
    val description: String? = null,
    val genre: String? = null,
    val status: String? = null,
    val visibility: String? = null,
    /** A date, sent as an ISO timestamp at UTC midnight. */
    @SerializedName("song_date") val songDate: String? = null,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("updated_at") val updatedAt: String? = null,
    /** Only in the list and the detail, not in create or update answers. */
    @SerializedName("owner_handle") val ownerHandle: String? = null,
    @SerializedName("owner_first_name") val ownerFirstName: String? = null,
    @SerializedName("owner_last_name") val ownerLastName: String? = null,
    /** Only in the list. */
    @SerializedName("lyric_count") val lyricCount: Int? = null,
    /**
     * The signed-in user's role: "owner", "editor" or "viewer". In the list and
     * the detail; missing from create and update answers (the user is the
     * owner or an editor there).
     */
    val role: String? = null
) {
    val songStatus: SongStatus get() = SongStatus.from(status)
    val songVisibility: SongVisibility get() = SongVisibility.from(visibility)
    val isOwner: Boolean get() = role == null || role == "owner"
    val canEdit: Boolean get() = role != "viewer"
    val ownerName: String
        get() = listOfNotNull(ownerFirstName, ownerLastName).joinToString(" ").trim()
            .ifEmpty { ownerHandle ?: "" }
}

data class Lyric(
    val id: Int,
    @SerializedName("user_id") val userId: Int? = null,
    /** Null for a standalone idea. */
    @SerializedName("song_id") val songId: Int? = null,
    val title: String? = null,
    val content: String,
    @SerializedName("section_type") val sectionType: String? = null,
    @SerializedName("section_order") val sectionOrder: Int? = null,
    val mood: String? = null,
    val notes: String? = null,
    val status: String? = null,
    @SerializedName("lyric_date") val lyricDate: String? = null,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("updated_at") val updatedAt: String? = null,
    /** Only in a song's lyrics. */
    @SerializedName("author_handle") val authorHandle: String? = null,
    @SerializedName("author_first_name") val authorFirstName: String? = null
) {
    val section: LyricSection get() = LyricSection.from(sectionType)
    val lyricStatus: LyricStatus get() = LyricStatus.from(status)

    /** The first two lines, joined and cut at 100 characters. */
    val preview: String
        get() {
            val text = content.lines().filter { it.isNotBlank() }.take(2).joinToString(" ")
            return if (text.length > 100) text.take(100) + "…" else text
        }
}

data class SongCollaborator(
    /** The collaboration row's id; missing in the answer to adding one. */
    val id: Int? = null,
    @SerializedName("song_id") val songId: Int? = null,
    @SerializedName("user_id") val userId: Int,
    val role: String? = null,
    val handle: String? = null,
    @SerializedName("first_name") val firstName: String? = null,
    @SerializedName("last_name") val lastName: String? = null,
    @SerializedName("created_at") val createdAt: String? = null
) {
    val collaboratorRole: CollaboratorRole get() = CollaboratorRole.from(role)
    val displayName: String
        get() = listOfNotNull(firstName, lastName).joinToString(" ").trim().ifEmpty { handle ?: "" }
}

data class SongsResponse(val songs: List<Song> = emptyList())

data class SongResponse(val song: Song? = null)

/** A song with its lyrics (by section order, then oldest first) and collaborators. */
data class SongDetailResponse(
    val song: Song,
    val lyrics: List<Lyric> = emptyList(),
    val collaborators: List<SongCollaborator> = emptyList()
)

data class LyricsResponse(val lyrics: List<Lyric> = emptyList())

data class LyricResponse(val lyric: Lyric? = null)

data class CollaboratorResponse(val collaborator: SongCollaborator? = null)

/** For creating and editing a song. Blank optional fields are sent as null. */
data class SongRequest(
    val title: String,
    val description: String?,
    val genre: String?,
    val status: String,
    val visibility: String,
    /** "yyyy-MM-dd", or null for none. */
    @SerializedName("song_date") val songDate: String?
)

/**
 * For creating and editing a lyric. On an edit, a null `song_id` or
 * `section_order` is left out of the JSON, so the backend keeps the current
 * one; the other fields are replaced.
 */
data class LyricRequest(
    val content: String,
    @SerializedName("song_id") val songId: Int?,
    val title: String?,
    @SerializedName("section_type") val sectionType: String,
    @SerializedName("section_order") val sectionOrder: Int?,
    val mood: String?,
    val notes: String?,
    val status: String
)

/** Adds a collaborator by handle, or changes the role of one already added. */
data class AddCollaboratorRequest(val handle: String, val role: String)

data class LyricOrderItem(val id: Int, @SerializedName("section_order") val sectionOrder: Int)

data class ReorderLyricsRequest(val lyricOrder: List<LyricOrderItem>)

interface LyricsApiService {

    // ─── Songs ───

    /** The user's own songs and those they collaborate on, newest song date first. */
    @GET("api/lyrics/songs")
    suspend fun getSongs(@Header("Authorization") token: String): Response<SongsResponse>

    /** The owner, a collaborator, or anyone for a public song (as a viewer); 404 otherwise. */
    @GET("api/lyrics/songs/{id}")
    suspend fun getSong(
        @Header("Authorization") token: String,
        @Path("id") id: Int
    ): Response<SongDetailResponse>

    @POST("api/lyrics/songs")
    suspend fun createSong(
        @Header("Authorization") token: String,
        @Body request: SongRequest
    ): Response<SongResponse>

    /** The owner or an editor; 403 otherwise. */
    @PUT("api/lyrics/songs/{id}")
    suspend fun updateSong(
        @Header("Authorization") token: String,
        @Path("id") id: Int,
        @Body request: SongRequest
    ): Response<SongResponse>

    /** Owner only (404 for anyone else). */
    @DELETE("api/lyrics/songs/{id}")
    suspend fun deleteSong(
        @Header("Authorization") token: String,
        @Path("id") id: Int
    ): Response<MessageResponse>

    // ─── Collaborators (owner only) ───

    /** 404 if no user has the handle; 400 for the owner's own handle. */
    @POST("api/lyrics/songs/{id}/collaborators")
    suspend fun addCollaborator(
        @Header("Authorization") token: String,
        @Path("id") id: Int,
        @Body request: AddCollaboratorRequest
    ): Response<CollaboratorResponse>

    @DELETE("api/lyrics/songs/{id}/collaborators/{userId}")
    suspend fun removeCollaborator(
        @Header("Authorization") token: String,
        @Path("id") id: Int,
        @Path("userId") userId: Int
    ): Response<MessageResponse>

    /** The owner or an editor: sets each lyric's section order. */
    @PUT("api/lyrics/songs/{id}/reorder")
    suspend fun reorderLyrics(
        @Header("Authorization") token: String,
        @Path("id") id: Int,
        @Body request: ReorderLyricsRequest
    ): Response<MessageResponse>

    // ─── Lyrics ───

    /** The user's ideas: lyrics not in a song, most recently changed first. */
    @GET("api/lyrics/standalone")
    suspend fun getStandaloneLyrics(@Header("Authorization") token: String): Response<LyricsResponse>

    @GET("api/lyrics/{id}")
    suspend fun getLyric(
        @Header("Authorization") token: String,
        @Path("id") id: Int
    ): Response<LyricResponse>

    /** With a song id, the user must be able to edit that song. */
    @POST("api/lyrics")
    suspend fun createLyric(
        @Header("Authorization") token: String,
        @Body request: LyricRequest
    ): Response<LyricResponse>

    /** The lyric's author, or an editor of its song. */
    @PUT("api/lyrics/{id}")
    suspend fun updateLyric(
        @Header("Authorization") token: String,
        @Path("id") id: Int,
        @Body request: LyricRequest
    ): Response<LyricResponse>

    @DELETE("api/lyrics/{id}")
    suspend fun deleteLyric(
        @Header("Authorization") token: String,
        @Path("id") id: Int
    ): Response<MessageResponse>
}
