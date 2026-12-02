package edu.bugtracker

import retrofit2.Response
import retrofit2.http.*

interface IssueApi {
    @GET("issues") suspend fun list(): List<RemoteIssue>
    @PUT("issues/{id}") suspend fun put(@Path("id") id: String, @Body issue: RemoteIssue): Response<Unit>
    @DELETE("issues/{id}") suspend fun delete(@Path("id") id: String): Response<Unit>
}
