package eu.kanade.tachiyomi.extension.es.olympus.generated

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Generado por scripts/openapi-to-kotlin.py desde OpenAPI saneado. No editar a mano. */

@Serializable
data class Error(
    val code: String? = null,
    val error: String? = null,
    val message: String? = null,
    val status: Int? = null,
)

@Serializable
data class GetCapitulosSeriesChaptersResponse200(
    val data: List<GetCapitulosSeriesChaptersResponse200DataItem>,
    val meta: GetCapitulosSeriesChaptersResponse200Meta,
)

@Serializable
data class GetDetalleSeriesListResponse200(
    val data: List<GetDetalleSeriesListResponse200DataItem>,
)

@Serializable
data class GetSeriesStatusResponse200(
    val data: GetSeriesStatusResponse200Data,
)

@Serializable
data class GetUserResponse200(
    val data: GetUserResponse200Data,
)

@Serializable
data class PostCapitulosChaptersReadRequest(
    @SerialName("chapter_id")
    val chapterId: Int,
    val type: String,
)

@Serializable
data class PostCapitulosChaptersReadResponse200(
    val message: String,
    val success: Boolean,
)

@Serializable
data class PostViewsTrackRequest(
    val chapterId: Int,
    val type: String,
)

@Serializable
data class GetCapitulosSeriesChaptersResponse200DataItem(
    val id: Int,
    val name: String,
    @SerialName("published_at")
    val publishedAt: String,
    @SerialName("read_by_auth")
    val readByAuth: Boolean,
    val team: GetCapitulosSeriesChaptersResponse200DataItemTeam? = null,
)

@Serializable
data class GetCapitulosSeriesChaptersResponse200Meta(
    @SerialName("current_page")
    val currentPage: Int,
    val from: Int? = null,
    @SerialName("last_page")
    val lastPage: Int,
    @SerialName("per_page")
    val perPage: Int,
    @SerialName("read_total")
    val readTotal: Int? = null,
    val to: Int? = null,
    val total: Int,
)

@Serializable
data class GetDetalleSeriesListResponse200DataItem(
    val cover: String? = null,
    val id: Int,
    val name: String,
    val slug: String,
    val type: String,
)

@Serializable
data class GetSeriesStatusResponse200Data(
    val bookmarked: Boolean,
    val id: Int,
    val liked: Boolean,
)

@Serializable
data class GetUserResponse200Data(
    @SerialName("admin_access")
    val adminAccess: Boolean,
    @SerialName("created_at")
    val createdAt: String,
    val email: String,
    val name: String,
    @SerialName("new_notification")
    val newNotification: Boolean,
)

@Serializable
data class GetCapitulosSeriesChaptersResponse200DataItemTeam(
    val id: Int,
    val name: String,
)
