package com.app.mealflow.core.network

import kotlinx.serialization.Serializable

@Serializable data class MaintenanceEventDto(val from: String? = null, val to: String, val at: String, val note: String? = null)

@Serializable data class MaintenanceRequestDto(
    val id: String, val title: String, val description: String? = null, val photoUrl: String? = null,
    val locationId: String? = null, val locationName: String? = null, val locationNote: String? = null,
    val vendorName: String? = null, val status: String = "REQUESTED", val quoteAmount: Double? = null, val quoteNote: String? = null,
    val scheduledAt: String? = null, val completedAt: String? = null, val completionPhotoUrl: String? = null,
    val paidAt: String? = null, val rejectReason: String? = null, val createdAt: String = "", val events: List<MaintenanceEventDto> = emptyList(),
)

@Serializable data class MaintenanceCreateRequest(val title: String, val description: String? = null, val photoUrl: String? = null, val locationId: String? = null, val locationNote: String? = null)
@Serializable data class MaintenanceVendorRequest(val vendorName: String)
@Serializable data class MaintenanceQuoteRequest(val amount: Double, val note: String? = null)
@Serializable data class MaintenanceScheduleRequest(val at: String)
@Serializable data class MaintenanceCompleteRequest(val photoUrl: String? = null)
