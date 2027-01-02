package com.app.mealflow.core.network

import kotlinx.serialization.Serializable

/** Money as the backend sends it: the amount is a string, never a float. */
@Serializable
data class MoneyDto(val amount: String, val currency: String = "EGP")

@Serializable data class LoginRequest(val email: String, val password: String)

@Serializable
data class LoginResponse(val token: String, val expiresAt: String, val userId: String, val tenantId: String, val roles: List<String>, val refreshToken: String, val refreshExpiresAt: String)
@Serializable data class RefreshRequest(val refreshToken: String)
@Serializable data class RefreshResponse(val token: String, val expiresAt: String, val refreshToken: String, val refreshExpiresAt: String, val userId: String, val tenantId: String, val roles: List<String>)
@Serializable data class LogoutRequest(val refreshToken: String)
@Serializable data class ForgotPasswordRequest(val email: String)
@Serializable data class ResetPasswordRequest(val token: String, val newPassword: String)
@Serializable data class GenericMessageDto(val message: String)

/** Turning a person's account off or back on. There is no delete: the history stays. */
@Serializable data class EmployeeActiveRequest(val active: Boolean)

@Serializable
data class EmployeeDto(
    val id: String,
    val userId: String,
    val departmentId: String? = null,
    val fullName: String,
    val email: String,
    val active: Boolean = true,
    /** The role codes the server assigns. A driver also carries EMPLOYEE, so this list is not a way to tell people apart. */
    val roles: List<String> = emptyList(),
    /** True for a service role (driver, office boy, buffet operator, vendor, finance, admin): not a person who orders. */
    val serviceRole: Boolean = false,
)

@Serializable data class DepartmentDto(val id: String, val name: String)

@Serializable
data class WalletDto(
    val totalSpending: MoneyDto,
    val amountPaid: MoneyDto,
    val outstanding: MoneyDto,
    val companyContributions: MoneyDto,
    val monthlyAllowance: MoneyDto? = null,
    val remainingMonthlyAllowance: MoneyDto? = null,
    val remainingDailyAllowance: MoneyDto? = null,
    /** Where what he owes comes from. The three add up to [outstanding]; a zero source is simply not shown. */
    val ordersOwed: MoneyDto? = null,
    val buffetOwed: MoneyDto? = null,
    val groupOwed: MoneyDto? = null,
    /** Money on the account that belongs to no order: it is part of the total and gets its own line. */
    val otherOwed: MoneyDto? = null,
    /** What the office boy is owed: the company tab plus his own credit. One component, one name, here and in the report. */
    val officeOwed: MoneyDto? = null,
    /** What the orders statement adds up to, so the two screens can be reconciled instead of argued about. */
    val ordersLedgerTotal: MoneyDto? = null,
    /** The part of those orders already paid in cash, so "orders" and "still owed" can both be explained. */
    val ordersPaidCash: MoneyDto? = null,
)

@Serializable
data class LedgerEntryDto(
    val transactionId: String,
    val type: String,
    val orderId: String? = null,
    val amount: MoneyDto,
    val memo: String? = null,
    val createdAt: String,
)

@Serializable
data class VendorDto(
    val id: String,
    val name: String,
    val nameAr: String? = null,
    val nameEn: String? = null,
    val type: String,
    val description: String? = null,
    val descriptionAr: String? = null,
    val descriptionEn: String? = null,
    val deliveryFee: MoneyDto,
    val active: Boolean = true,
    val imageUrl: String? = null,
    val phone: String? = null,
    /** Minutes from order to ready. Null when the restaurant has not stated one; the card hides it then. */
    val prepMinutes: Int? = null,
)

@Serializable
data class MenuItemDto(
    val id: String,
    val categoryId: String,
    val name: String,
    val nameAr: String? = null,
    val nameEn: String? = null,
    val description: String? = null,
    val price: MoneyDto,
    val available: Boolean = true,
    val imageUrl: String? = null,
)

@Serializable data class MenuCategoryDto(val id: String, val name: String, val nameAr: String? = null, val nameEn: String? = null, val items: List<MenuItemDto> = emptyList())

@Serializable data class MenuDto(val vendor: VendorDto, val categories: List<MenuCategoryDto>,
    // A kitchen that is closed shows its dishes and says so, instead of letting an order be built that the server refuses.
    val openNow: Boolean = true, val opensAt: String? = null, val closesAt: String? = null, val closedReason: String? = null)

@Serializable data class OrderLineRequest(val itemId: String, val quantity: Int, val optionIds: List<String> = emptyList())

/** The whole new line list of an order being changed. Quantities and removals only; the server re-prices it. */
@Serializable data class UpdateOrderLinesRequest(val lines: List<OrderLineRequest>, val note: String? = null)

@Serializable data class OptionDto(val id: String, val name: String, val priceDelta: MoneyDto, val available: Boolean = true)

@Serializable data class OptionGroupDto(val id: String, val name: String, val multi: Boolean = false, val required: Boolean = false,
    val minSelect: Int = 0, val maxSelect: Int = 1, val options: List<OptionDto> = emptyList())

@Serializable data class CreateOptionGroupRequest(val name: String, val multi: Boolean, val required: Boolean, val minSelect: Int, val maxSelect: Int)

@Serializable data class CreateOptionRequest(val name: String, val priceDelta: String)

@Serializable data class VendorSettlementPeriodRequest(val vendorId: String, val from: String, val to: String, val commissionRate: String,
    /** What is being settled: ORDERS, SUPPLIES, MAINTENANCE, GIFTS or CATERING. Null is the restaurant's meals. */
    val kind: String? = null)

@Serializable data class VendorSettlementPayRequest(val payoutReference: String)

@Serializable data class VendorSettlementVoidRequest(val reason: String)

@Serializable data class VendorSettlementPreviewDto(val vendorId: String, val vendorName: String, val from: String, val to: String, val gross: Double,
    val commissionRate: Double, val commission: Double, val net: Double, val orderCount: Int,
    // The server sends these two and the screen dropped them, so the numbers on it did not add up: the net is the
    // gross minus the commission minus the cash the restaurant already took, and "position" says who owes whom.
    val cashCollected: Double = 0.0, val position: String? = null)

// The settlement endpoints send money as JSON numbers (90.0000), not as strings like the rest of the API. Reading them
// as strings threw a serialization error, and the screen said "something went wrong" over data that had arrived fine.
@Serializable data class VendorSettlementDto(val id: String, val vendorId: String, val vendorName: String, val periodStart: String, val periodEnd: String,
    val gross: Double, val commissionRate: Double, val commission: Double, val net: Double, val orderCount: Int, val status: String,
    val payoutReference: String? = null,
    /** The kind this settlement pays for; a server older than the kinds sends none, which is the restaurant's meals. */
    val kind: String? = null)

@Serializable data class PlaceOrderRequest(
    val vendorId: String,
    val lines: List<OrderLineRequest>,
    val note: String? = null,
    /** Where this order goes: a snapshot, so a later change to the company pin does not move an order already sent. */
    val deliveryLatitude: Double? = null,
    val deliveryLongitude: Double? = null,
    val deliveryLabel: String? = null,
    val deliveryNote: String? = null,
    /** Null means as soon as possible; a timestamp means the customer picked the arrival time. */
    val scheduledFor: String? = null,
)

@Serializable
data class OrderLineDto(val itemId: String, val name: String, val unitPrice: MoneyDto, val quantity: Int, val total: MoneyDto, val options: String? = null, val optionIds: List<String> = emptyList())

@Serializable
data class OrderQuoteDto(
    val vendorId: String,
    val vendorName: String,
    val lines: List<OrderLineDto>,
    val itemsTotal: MoneyDto,
    val deliveryFee: MoneyDto,
    val deliverySubsidy: MoneyDto,
    val companySubsidy: MoneyDto,
    val employeePays: MoneyDto,
    val notes: List<SubsidyNoteDto> = emptyList(),
)

@Serializable
data class OrderDto(
    val id: String,
    val employeeId: String,
    val employeeName: String = "",
    val vendorId: String,
    val vendorName: String,
    val status: String,
    val paymentStatus: String,
    /** CASH or DEFERRED, as the order was placed. Absent on older servers, which offered both ways at once. */
    val paymentMode: String? = null,
    val lines: List<OrderLineDto> = emptyList(),
    val itemsTotal: MoneyDto,
    val deliveryFee: MoneyDto,
    val companySubsidy: MoneyDto,
    val employeePays: MoneyDto,
    val note: String? = null,
    val createdAt: String,
    /** When the person asked to receive it. Null means "as soon as possible". */
    val scheduledFor: String? = null,
    /** The restaurant's preparation time in minutes, as it stood when the order was placed. */
    val prepMinutes: Int? = null,
    /**
     * The last moment this order can be cancelled or edited: pickup time minus preparation time. The server owns this
     * because only it knows the clock the kitchen works to; the app falls back to computing it from the two fields
     * above when the server has not sent it.
     */
    val cancellationCutoffAt: String? = null,
    /** The server's own answer. Null means "work it out from the cutoff". */
    val canCancel: Boolean? = null,
    val canEdit: Boolean? = null,
    /**
     * The kitchen has started, so cancelling is a question now: PENDING while the restaurant has not answered, APPROVED
     * when it called the order off, REJECTED when it refused. Null means no question was asked.
     */
    val cancelRequestStatus: String? = null,
    /** What the restaurant said when it refused or called the order off. The employee reads the reason, not just the state. */
    val cancellationReason: String? = null,
    /** Where the person asked for it: the office, the room, a word for the driver. The server sends it with the order. */
    val deliveryLabel: String? = null,
    /**
     * Every state this order has been through, with the time and who did it. A cancelled or rejected order keeps its
     * whole history here: the record is never deleted, it is closed with a state.
     */
    val history: List<OrderStatusEventDto> = emptyList(),
)

/** Why the kitchen refused an order or called it off. The employee reads it on the order and in the notification. */
@Serializable data class OrderActionRequest(val reason: String? = null)

/** One entry of an order's history: what happened, when, and who did it. */
@Serializable data class OrderStatusEventDto(
    val at: String,
    val status: String,
    val by: String? = null,
    val reason: String? = null,
)

/** A restaurant cancelling an order it has already started preparing. The reason is required. */
@Serializable data class VendorCancelRequest(val reason: String)

// ---- catering ----
/**
 * A company event the office feeds: the service coordinator opens it with a date, a headcount and a budget per person,
 * the company owner approves and pays, the office receives the food, and the invoice is on the company. Never on the
 * employee and never out of an allowance.
 */
@Serializable data class CateringEventDto(
    val id: String,
    val title: String,
    val date: String,
    val headcount: Int,
    val perPersonBudget: MoneyDto,
    val status: String,
    val vendorName: String? = null,
    val offerId: String? = null,
    val offerTotal: MoneyDto? = null,
    val invoiceNumber: String? = null,
    val approvedBy: String? = null,
    val approvedAt: String? = null,
    val receivedAt: String? = null,
    val offers: List<CateringOfferDto> = emptyList(),
)

@Serializable data class CateringOfferDto(
    val id: String,
    val vendorId: String,
    val vendorName: String,
    val perPerson: MoneyDto,
    val total: MoneyDto,
    val menuSummary: String? = null,
    val selected: Boolean = false,
)

@Serializable data class CreateCateringEventRequest(val title: String, val date: String, val headcount: Int, val perPersonBudget: String)
@Serializable data class CreateCateringOfferRequest(val vendorId: String, val perPerson: String, val menuSummary: String? = null)

/** The owner confirming he took a member's share. Only the owner can send this. */
@Serializable data class GroupMemberPaymentRequest(val amount: String, val note: String? = null)

/**
 * What the order owner has to collect, in the three numbers he asked for: what he paid the restaurant, what the members
 * owe him after their own allowance, and what the company owes him (settled at the end of the month).
 */
@Serializable data class OwnerCollectSummaryDto(
    val paidToRestaurant: MoneyDto? = null,
    val membersOweTotal: MoneyDto? = null,
    val membersPaidTotal: MoneyDto? = null,
    val companyOwesOwner: MoneyDto? = null,
    val settledAtMonthEnd: Boolean = true,
)

@Serializable
data class PolicyDto(
    val id: String,
    val name: String,
    val scope: String,
    val scopeRef: String? = null,
    val kind: String,
    val value: Double,
    val active: Boolean = true,
)

// ---- admin requests ----
@Serializable data class NameRequest(val name: String)
@Serializable data class ActiveRequest(val active: Boolean)
@Serializable data class I18nCatalogueDto(val language: String? = null, val messages: Map<String, String> = emptyMap())

@Serializable data class CategoryDto(val id: String, val name: String, val nameAr: String? = null, val nameEn: String? = null)

@Serializable
data class AddEmployeeRequest(
    val fullName: String,
    val email: String,
    val initialPassword: String,
    val departmentId: String? = null,
    val roles: List<String>? = null,
)

@Serializable
data class CreatePolicyRequest(val name: String, val scope: String = "COMPANY", val kind: String, val value: Double)

@Serializable
data class AllowanceRequest(val monthlyAmount: Double? = null, val dailyAmount: Double? = null, val perOrderCap: Double? = null)

/** The company allowance as the admin screen reads and writes it: one call, one object. Null means no cap. */
@Serializable
data class AllowanceSettingsDto(
    val mealPercent: Double? = null,
    val deliveryPercent: Double? = null,
    val dailyCap: Double? = null,
    val monthlyCap: Double? = null,
    val perOrderCap: Double? = null,
)

@Serializable
data class CreateVendorRequest(val name: String, val type: String, val description: String? = null, val deliveryFee: Double? = null, val phone: String? = null)

@Serializable data class PhoneRequest(val phone: String?)

/** Preparation time in minutes. Null clears it, so the card hides the line. */
@Serializable data class PrepMinutesRequest(val minutes: Int? = null)

@Serializable
data class CreateItemRequest(val categoryId: String, val name: String, val nameAr: String? = null, val nameEn: String? = null,
    val description: String? = null, val price: Double, val imageUrl: String? = null)

@Serializable
data class UpdateItemRequest(val name: String? = null, val nameAr: String? = null, val nameEn: String? = null,
    val price: Double? = null, val available: Boolean? = null, val imageUrl: String? = null)

/** Who pays for one catalogue item: COMPANY, EMPLOYEE, or PARTIAL with a percentage. Null = the company's policies decide. */
@Serializable data class ItemSubsidyDto(val owner: String? = null, val percent: Double? = null)

@Serializable data class ItemSubsidyRequest(val subsidyOwner: String? = null, val subsidyPercent: Double? = null)

@Serializable
data class RegisterCompanyRequest(val companyName: String, val adminFullName: String, val adminEmail: String, val adminPassword: String)

@Serializable data class CompanyDto(val id: String, val name: String)

// ---- shared (group) orders ----
@Serializable data class DirectoryEntryDto(val id: String, val fullName: String)

@Serializable
data class GroupMemberDto(
    val employeeId: String,
    val employeeName: String = "",
    val lines: List<OrderLineDto> = emptyList(),
    val itemsTotal: MoneyDto,
    val deliveryShare: MoneyDto,
    val companySubsidy: MoneyDto,
    val employeePays: MoneyDto,
    /** How much of this member's own allowance went on his own share. Never the order's allowance as a whole. */
    val allowanceApplied: MoneyDto? = null,
    /** What this member owes the order owner after his allowance: his share minus what the company covered. */
    val amountDueToOwner: MoneyDto? = null,
    /** The owner is the only one who confirms he received the money. */
    val paidToOwnerAt: String? = null,
    val paidToOwnerAmount: MoneyDto? = null,
)

@Serializable
data class GroupOrderDto(
    val me: String,
    val id: String,
    val title: String,
    val shareCode: String,
    val organizerId: String,
    val organizerName: String = "",
    val vendorId: String,
    val vendorName: String,
    val status: String,
    /** CASH or DEFERRED; the newest build sends it here, older ones only on /settlement. */
    val paymentMode: String? = null,
    val canAddItems: Boolean = false,
    val canReduceItems: Boolean = false,
    val deliveryFee: MoneyDto,
    val consolidated: List<OrderLineDto> = emptyList(),
    val members: List<GroupMemberDto> = emptyList(),
    val itemsTotal: MoneyDto,
    val companySubsidy: MoneyDto,
    val employeesPay: MoneyDto,
    val createdAt: String,
    val closesAt: String? = null,
    val confirmedAt: String? = null,
)

@Serializable
data class GroupSummaryDto(
    val id: String,
    val title: String,
    val vendorName: String,
    val status: String,
    val organizerName: String = "",
    val memberCount: Int,
    val itemCount: Int,
    val myPays: MoneyDto,
    val createdAt: String,
    val closesAt: String? = null,
)

/** How the members settle a shared order: cash among themselves, or deferred to the company. */
@Serializable data class GroupPaymentModeRequest(val mode: String)

/**
 * Money arrives both ways: {amount, currency} from most endpoints, and a bare number from older builds of the
 * settlement endpoint. Read either into MoneyDto, so a screen keeps working across a deploy.
 */
object MoneyFlexibleSerializer : kotlinx.serialization.KSerializer<MoneyDto> {
    override val descriptor = kotlinx.serialization.descriptors.PrimitiveSerialDescriptor("MoneyFlexible", kotlinx.serialization.descriptors.PrimitiveKind.STRING)

    override fun deserialize(decoder: kotlinx.serialization.encoding.Decoder): MoneyDto {
        val input = decoder as? kotlinx.serialization.json.JsonDecoder ?: return MoneyDto(decoder.decodeString())
        return when (val el = input.decodeJsonElement()) {
            is kotlinx.serialization.json.JsonObject -> MoneyDto(
                amount = (el["amount"] as? kotlinx.serialization.json.JsonPrimitive)?.content ?: "0",
                currency = (el["currency"] as? kotlinx.serialization.json.JsonPrimitive)?.content ?: "EGP",
            )
            is kotlinx.serialization.json.JsonPrimitive -> MoneyDto(el.content, "EGP")
            else -> MoneyDto("0")
        }
    }

    override fun serialize(encoder: kotlinx.serialization.encoding.Encoder, value: MoneyDto) {
        encoder.encodeSerializableValue(MoneyDto.serializer(), value)
    }
}

@Serializable
data class GroupSettlementMemberDto(
    val employeeId: String,
    val employeeName: String = "",
    @Serializable(with = MoneyFlexibleSerializer::class) val cashShare: MoneyDto = MoneyDto("0"),
    @Serializable(with = MoneyFlexibleSerializer::class) val allowance: MoneyDto = MoneyDto("0"),
    @Serializable(with = MoneyFlexibleSerializer::class) val paidAmount: MoneyDto? = null,
    val paidToOrganizer: Boolean = false,
)

@Serializable
data class GroupSettlementDto(
    val paymentMode: String = "DEFERRED",
    @Serializable(with = MoneyFlexibleSerializer::class) val total: MoneyDto = MoneyDto("0"),
    @Serializable(with = MoneyFlexibleSerializer::class) val organizerPaidToVendor: MoneyDto = MoneyDto("0"),
    @Serializable(with = MoneyFlexibleSerializer::class) val companyPaysVendor: MoneyDto = MoneyDto("0"),
    val members: List<GroupSettlementMemberDto> = emptyList(),
)

@Serializable data class CreateGroupRequest(val vendorId: String, val title: String? = null,val closesAt: String? = null)
@Serializable data class JoinGroupRequest(val code: String)
@Serializable data class InviteRequest(val employeeId: String)
@Serializable data class GroupItemRequest(val itemId: String, val quantity: Int, val optionIds: List<String> = emptyList())
@Serializable data class MyItemsRequest(val items: List<GroupItemRequest>)

// ---- notifications ----
@Serializable
data class NotificationDto(
    val id: String,
    val type: String,
    val title: String,
    val body: String,
    val targetType: String? = null,
    val targetId: String? = null,
    val read: Boolean = false,
    val createdAt: String,
)

@Serializable data class UnreadDto(val count: Long)
@Serializable data class DeviceRequest(val token: String, val platform: String = "android", val language: String = "en")

// ---- shared order chat ----
@Serializable
data class ChatMessageDto(
    val id: String,
    val kind: String,
    val senderId: String? = null,
    val senderName: String = "",
    val text: String? = null,
    val payload: String? = null,
    val status: String? = null,
    val createdAt: String,
)

@Serializable data class SendMessageRequest(val text: String)

// ---- assistant ----
@Serializable data class AssistantChatRequest(val message: String)
@Serializable data class DraftLineDto(val itemId: String, val name: String, val quantity: Int, val unitPrice: MoneyDto)

@Serializable
data class DraftDto(
    val id: String,
    val vendorId: String,
    val vendorName: String,
    val lines: List<DraftLineDto> = emptyList(),
    val itemsTotal: MoneyDto,
    val deliveryFee: MoneyDto,
    val companySubsidy: MoneyDto,
    val employeePays: MoneyDto,
    val notes: List<SubsidyNoteDto> = emptyList(),
)

@Serializable
data class AssistantReplyDto(val language: String, val text: String, val quickReplies: List<String> = emptyList(), val draft: DraftDto? = null)

@Serializable data class AssistantMessageDto(val role: String, val text: String, val createdAt: String)
@Serializable data class ConfirmedDto(val orderId: String, val vendorName: String, val status: String, val employeePays: MoneyDto)

// ---- calls to the vendor ----
@Serializable data class StartCallRequest(val channel: String)
@Serializable data class CallNoteRequest(val note: String)
@Serializable data class CallAnalysisDto(val outcome: String, val etaMinutes: Int? = null)

@Serializable
data class CallDto(
    val id: String,
    val targetKind: String,
    val targetId: String,
    val channel: String,
    val status: String,
    val roomUrl: String? = null,
    val vendorPhone: String? = null,
    val vendorName: String = "",
    val callerName: String = "",
    val outcome: String? = null,
    val etaMinutes: Int? = null,
    val note: String? = null,
    val createdAt: String,
    val answeredAt: String? = null,
    val endedAt: String? = null,
)

@Serializable
data class StockDto(
    val id: String, val vendorId: String, val menuItemId: String? = null, val sku: String? = null, val name: String, val unit: String,
    val onHand: Double, val reserved: Double, val available: Double, val lowStockThreshold: Double, val status: String, val updatedAt: String,
)
@Serializable data class CreateStockRequest(val menuItemId: String? = null, val sku: String? = null, val name: String, val unit: String, val openingQuantity: Double, val lowStockThreshold: Double)
@Serializable data class StockAdjustmentRequest(val quantityDelta: Double, val reason: String, val idempotencyKey: String)
@Serializable data class RecipeLineRequest(val stockItemId: String,val quantityPerMenuItem: Double)
@Serializable data class RecipeRequest(val components: List<RecipeLineRequest>)
@Serializable data class RecipeComponentDto(val stockItemId: String,val stockName: String,val unit: String,val quantityPerMenuItem: Double)


@Serializable data class BuffetSessionDto(
    val id: String, val vendorId: String, val name: String, val nameEn: String? = null, val description: String? = null,
    val descriptionEn: String? = null,
    val startsAt: String, val endsAt: String, val capacity: Int, val status: String,
    // How many places are still free: the number a person needs before deciding, which the screen used to leave out.
    val bookedSeats: Int = 0, val seatsLeft: Int = capacity
)
@Serializable data class CreateBuffetRequest(
    val vendorId: String, val name: String, val description: String? = null,
    val startsAt: String, val endsAt: String, val capacity: Int
)
@Serializable data class BuffetItemDto(
    val id: String, val sessionId: String, val name: String, val nameEn: String? = null, val description: String? = null,
    val descriptionEn: String? = null,
    val price: Double, val quantity: Int, val active: Boolean,val stockItemId: String? = null,val perPersonQuantity: Double? = null
)
@Serializable data class CreateBuffetItemRequest(val name: String, val description: String? = null, val price: Double, val quantity: Int,
    val stockItemId: String? = null,val perPersonQuantity: Double? = null)
@Serializable data class BuffetLineRequest(val buffetItemId: String, val quantity: Int)
@Serializable data class BuffetReservationRequest(val headCount: Int, val idempotencyKey: String, val lines: List<BuffetLineRequest>? = null,
    /** Cash now, cash in a week, or the tab: sent as chosen, and the server keeps that word. */
    val paymentMode: String? = null)
@Serializable data class BuffetQuoteRequest(val headCount: Int, val lines: List<BuffetLineRequest>? = null)
@Serializable data class BuffetPriceDto(val itemsTotal: Double = 0.0, val companySubsidy: Double = 0.0, val employeePays: Double = 0.0)
@Serializable data class BuffetAttendRequest(val count: Int? = null)
@Serializable data class BuffetReservationDto(val id: String, val sessionId: String, val headCount: Int, val status: String, val createdAt: String,
    val chargeAmount: Double = 0.0, val companySubsidy: Double = 0.0, val employeePays: Double = 0.0,
    /** Who booked it, so the person handing the meal over knows whose it is. */
    val employeeName: String = "",
    /** Set the moment the meal is actually handed over. That timestamp is the consumption record. */
    val deliveredAt: String? = null,
    /** When the counter took the cash for this booking. */
    val cashCollectedAt: String? = null,
    /** Who actually came, and how many of the people the order was booked for: the operator marks it at the counter. */
    val attendedCount: Int? = null,
    val attendedAt: String? = null,
    val attendedBy: String? = null,
    /** DEFERRED is on the account; CREDIT_WEEK is cash the counter takes and closes at the end of the week. */
    val paymentMode: String? = null,
    /** The day the week's cash falls due, when the booking is week cash. */
    val cashDueAt: String? = null,
    val deliveredBy: String? = null)
@Serializable data class OrderReportSummaryDto(val orders: Long, val amount: String, val companySubsidy: String, val employeePays: String)
/** One choice in a team poll. It has a real id: the vote names the id, never the text, so renaming a choice cannot mis-count. */
@Serializable data class TeamPollOptionDto(val id: String, val text: String)

/** Who voted for one choice, and when. */
@Serializable data class TeamPollVoterDto(val employeeId: String, val name: String, val at: String)

/** What one choice got: the votes, the share of the poll, and who is behind them. */
@Serializable data class TeamPollResultDto(
    val optionId: String,
    val text: String,
    val votes: Int = 0,
    val percent: Double = 0.0,
    val voters: List<TeamPollVoterDto> = emptyList(),
)

@Serializable data class TeamPollDto(
    val id: String,
    val vendorId: String,
    val title: String,
    val options: List<TeamPollOptionDto> = emptyList(),
    val closesAt: String,
    val status: String,
    val totalVotes: Int = 0,
    val results: List<TeamPollResultDto> = emptyList(),
    /** The choice this account already voted for, so the screen can say so instead of asking again. */
    val myVoteOptionId: String? = null,
)
@Serializable data class CreateTeamPollRequest(val vendorId: String, val title: String, val options: List<String>, val closesAt: String)
@Serializable data class VoteTeamPollRequest(val optionId: String)

@Serializable data class RecurringOrderDto(
    val id: String, val vendorId: String, val scheduleKind: String, val daysOfWeek: List<Int>,
    val localTime: String, val orderPayload: String, val active: Boolean, val nextRunAt: String? = null
)
@Serializable data class CreateRecurringOrderRequest(
    val vendorId: String, val scheduleKind: String, val daysOfWeek: List<Int>,
    val localTime: String, val orderPayload: String
)

@Serializable data class NotificationPreferenceDto(val category: String, val pushEnabled: Boolean, val inAppEnabled: Boolean)
@Serializable data class NotificationPreferenceRequest(val category: String, val pushEnabled: Boolean, val inAppEnabled: Boolean)

@Serializable data class AssignDeliveryRequest(val driverUserId: String, val estimatedAt: String? = null)
@Serializable data class DeliveryTrackingDto(
    val id: String, val orderId: String, val status: String, val estimatedAt: String? = null,
    val latitude: Double? = null, val longitude: Double? = null, val accuracyMeters: Double? = null,
    val lastLocationAt: String? = null, val etaMinutes: Int? = null, val distanceMeters: Int? = null, val etaSource: String? = null,
    val driverName: String? = null, val events: List<DeliveryEventDto> = emptyList(), val path: List<DeliveryPointDto> = emptyList(),
    val destination: DeliveryDestinationDto? = null
)
@Serializable data class DeliveryEventDto(val status: String, val at: String)
@Serializable data class DeliveryPointDto(val latitude: Double, val longitude: Double, val at: String? = null)

@Serializable data class DeliveryDestinationDto(val latitude: Double, val longitude: Double, val label: String? = null)
@Serializable data class DeliveryDestinationRequest(val latitude: Double, val longitude: Double, val label: String? = null)
@Serializable data class DriverDeliveryDto(val id: String,val orderId: String,val status: String,val estimatedAt: String? = null,val updatedAt: String)

/** One delivery as the administrator and the coordinator see it: whose order, whose driver, and where it has got to. */
@Serializable data class AdminDeliveryDto(
    val id: String,
    val orderId: String,
    val orderStatus: String = "",
    val vendorName: String = "",
    val employeeName: String = "",
    val driverName: String? = null,
    val status: String = "",
    val estimatedAt: String? = null,
    val lastLocationAt: String? = null,
    val etaMinutes: Int? = null,
    val updatedAt: String = "",
)
/** An order that is ready and waiting for a driver to take it. The pool belongs to the company, not to one driver. */
@Serializable data class AvailableDeliveryDto(
    val orderId: String,
    val vendorName: String = "",
    val employeeName: String = "",
    val deliveryLabel: String? = null,
    val deliveryFee: Double = 0.0,
    val readySince: String? = null,
    val offeredUntil: String? = null,
    val offeredToMe: Boolean = false,
)

@Serializable data class DriverLocationRequest(val latitude: Double,val longitude: Double,val accuracyMeters: Double? = null)
@Serializable data class DriverStatusRequest(val status: String)

@Serializable data class NutritionDto(
    val menuItemId: String,val caloriesKcal: Int,val proteinG: Double,val carbohydratesG: Double,
    val fatG: Double,val fiberG: Double,val servingSize: String? = null,
    val dietaryTags: List<String> = emptyList(),val allergens: List<String> = emptyList(),val verified: Boolean = false
)
@Serializable data class FoodPreferencesDto(val dietaryTags: List<String> = emptyList(),val excludedAllergens: List<String> = emptyList(),val dailyCalorieTarget: Int? = null)
@Serializable data class FoodPreferencesRequest(val dietaryTags: List<String> = emptyList(),val excludedAllergens: List<String> = emptyList(),val dailyCalorieTarget: Int? = null)
@Serializable data class RecommendationDto(
    val menuItemId: String,val vendorId: String,val vendorName: String,val itemName: String,
    val description: String? = null,val price: Double,val caloriesKcal: Int? = null,val proteinG: Double? = null,
    val dietaryTags: List<String> = emptyList(),val allergens: List<String> = emptyList(),val reason: String
)

@Serializable data class NutritionRequest(
    val caloriesKcal: Int,val proteinG: Double,val carbohydratesG: Double,val fatG: Double,val fiberG: Double,
    val servingSize: String? = null,val dietaryTags: List<String> = emptyList(),val allergens: List<String> = emptyList(),val verified: Boolean = false
)

@Serializable data class DailyNutritionDto(
    val date: String,val caloriesKcal: Int,val proteinG: Double,val carbohydratesG: Double,
    val fatG: Double,val fiberG: Double,val calorieTarget: Int? = null
)

/** One employee's line in the unified report: what he spent on each service and what he still owes. */
@Serializable
data class UnifiedReportRowDto(
    val employeeId: String = "",
    val employee: String = "",
    val email: String = "",
    val restaurantsSpent: Double = 0.0,
    val restaurantsOwed: Double = 0.0,
    val buffetSpent: Double = 0.0,
    val buffetOwed: Double = 0.0,
    val officeSpent: Double = 0.0,
    val officeOwed: Double = 0.0,
    val groupOwed: Double = 0.0,
    val otherOwed: Double = 0.0,
    val allowanceUsed: Double = 0.0,
    val totalSpent: Double = 0.0,
    val totalOwed: Double = 0.0,
)

@Serializable
data class UnifiedReportTotalsDto(
    /** Everything spent, the company's share included — not the same thing as the wallet's totalSpending. */
    val consumption: Double = 0.0,
    val allowances: Double = 0.0,
    val restaurantsSpent: Double = 0.0,
    val buffetSpent: Double = 0.0,
    val officeSpent: Double = 0.0,
    /** What the employees owe; this is the number the wallet calls outstanding. */
    val owedByEmployees: Double = 0.0,
)

@Serializable
data class UnifiedReportDto(
    val from: String = "",
    val to: String = "",
    val totals: UnifiedReportTotalsDto = UnifiedReportTotalsDto(),
    val rows: List<UnifiedReportRowDto> = emptyList(),
)

@Serializable data class ReportDimensionDto(val name: String,val orders: Long,val amount: String,val companySubsidy: String,val employeePays: String)

@Serializable data class CreatePaymentRequest(val provider: String,val amount: Double,val idempotencyKey: String,val orderId: String)
@Serializable data class PaymentIntentDto(
    val id: String,val provider: String,val providerReference: String? = null,val amount: Double,val currency: String,
    val status: String,val checkoutUrl: String? = null,val failureReason: String? = null,val createdAt: String,val settledAt: String? = null,
    /** The payment provider's own reference for a refund; null when the provider gave none. */
    val refundReference: String? = null,val refundedAt: String? = null
)
@Serializable data class PaymentBalanceDto(val orderId: String,val employeeContribution: Double,val reservedOrPaid: Double,val remaining: Double)

@Serializable data class PendingPaymentDto(
    val id: String,val provider: String,val orderId: String,val employeeName: String,val employeeEmail: String,
    val amount: Double,val status: String,val createdAt: String,
    // A cancelled order where the office boy already took the cash owes a refund; one cancelled before he took it owes
    // nothing. The flag is what tells the finance person which of the two he is reading.
    val cashCollected: Boolean = false
)

/** One cash payment the office boy still has to collect, or has collected and may have to give back. */
@Serializable data class CashToCollectDto(
    val id: String,val orderId: String,val employeeName: String,val amount: Double,val status: String,
    val createdAt: String,val cashCollectedAt: String? = null
)
@Serializable data class ConfirmSettlementRequest(val settlementReference: String)
/** The reason and the reference are what makes a refund reconcilable; the amount is null for the whole payment. */
@Serializable data class RefundPaymentRequest(val reason: String, val settlementReference: String, val amount: Double? = null)

/** One purchase of office stock from a registered supplier. The supplier is left out when the supplier himself records it. */
@Serializable data class SuppliesPurchaseRequest(val vendorId: String? = null, val purchasedOn: String? = null, val amount: String,
    val item: String? = null, val note: String? = null, val idempotencyKey: String? = null)
@Serializable data class SuppliesPurchaseDto(val id: String, val vendorId: String, val vendorName: String, val purchasedOn: String,
    val amount: Double, val item: String? = null, val note: String? = null, val settled: Boolean = false,
    val recordedBySupplier: Boolean = false, val createdAt: String)

@Serializable data class AuditEventDto(
    val id: String,val actorId: String? = null,val action: String,val resourceType: String,
    val resourceId: String? = null,val details: String = "{}",val createdAt: String
)

@Serializable data class MyBuffetReservationDto(
    val id: String,val sessionId: String,val sessionName: String,val sessionNameEn: String? = null,val headCount: Int,val status: String,val startsAt: String,val endsAt: String,
    val chargeAmount: Double = 0.0,
    /** When the meal was handed over; null means it has not been collected yet. */
    val deliveredAt: String? = null,
    /** The way it was booked, as chosen: CASH, CASH_IN_A_WEEK, or DEFERRED. */
    val paymentMode: String? = null,
    /** What this person pays themselves, and when a week's cash falls due. */
    val employeePays: Double = 0.0,
    val cashDueAt: String? = null,
    val cashCollected: Boolean = false,
)

/** One line of a buffet session's consumption: who collected, how many, and when. */
@Serializable data class BuffetConsumptionDto(
    val reservationId: String, val employeeName: String = "", val headCount: Int,
    val deliveredAt: String? = null, val deliveredBy: String? = null, val status: String = "",
)

/** One line of an employee's statement: what the order cost, what the company paid and what he paid himself. */
@Serializable data class OrderStatementRowDto(
    val orderId: String,
    val vendorName: String = "",
    val createdAt: String = "",
    val status: String = "",
    val itemsTotal: MoneyDto,
    val deliveryFee: MoneyDto,
    val companySubsidy: MoneyDto,
    val employeePays: MoneyDto,
    val paymentMethod: String? = null,
    val paymentStatus: String? = null,
    /** Cancelled, rejected and unfinished orders stay in the statement with their state; nothing is hidden. */
    val cancelledReason: String? = null,
    /** Set on the line that carries the company's allowance for the order (COMPANY_SUBSIDY_EXPENSE); null on an order. */
    val type: String? = null,
)

@Serializable data class OrderStatementDto(
    val from: String? = null,
    val to: String? = null,
    val rows: List<OrderStatementRowDto> = emptyList(),
    val ordersTotal: MoneyDto? = null,
    val companyTotal: MoneyDto? = null,
    val employeeTotal: MoneyDto? = null,
)

@Serializable data class OrderRatingDto(val id: String, val orderId: String, val foodStars: Int,
    val deliveryStars: Int? = null, val comment: String? = null, val createdAt: String? = null)

@Serializable data class RateOrderRequest(val foodStars: Int, val deliveryStars: Int? = null, val comment: String? = null)

@Serializable data class VendorRatingDto(val vendorId: String, val foodAverage: Double = 0.0, val count: Long = 0,
    val recent: List<OrderRatingDto> = emptyList())

/** Nutrition for one item, as the whole-menu call returns it: what the item is, and what it would do to someone allergic to it. */
@Serializable data class MenuItemDietDto(
    val menuItemId: String,
    val dietaryTags: List<String> = emptyList(),
    val allergens: List<String> = emptyList(),
    val caloriesKcal: Int? = null,
    val verified: Boolean = false,
)

/**
 * One line of the subsidy explanation. The server sends the policy and the amount as data; the sentence is built here so
 * it reads in the app's language. policyName is the company's own wording; policyNameAr is the same wording in
 * Arabic, and the Arabic app shows that one when the company wrote it.
 */
@Serializable
data class SubsidyNoteDto(
    val policyId: String? = null,
    val policyName: String? = null,
    val policyNameAr: String? = null,
    val scope: String? = null,
    val kind: String? = null,
    val value: Double? = null,
    val amount: MoneyDto? = null,
)

@Serializable data class UploadedImageDto(val id: String, val url: String)

@Serializable data class VendorManagerDto(val employeeId: String, val fullName: String)
@Serializable data class VendorManagerRequest(val employeeId: String)

/** One of the office boy's own suppliers: his money, his purchases, his settlement day. */
@Serializable data class SupplierAccountDto(
    val id: String, val supplierName: String, val vendorId: String? = null, val cycle: String,
    val owed: Double, val nextSettlement: String? = null, val lastPurchaseOn: String? = null, val lastPaymentOn: String? = null
)
@Serializable data class SupplierEntryDto(val id: String, val kind: String, val item: String? = null, val amount: Double,
                                          val on: String, val reference: String? = null)
@Serializable data class SupplierPurchaseRequest(val vendorId: String, val supplierName: String? = null, val item: String,
                                                val amount: Double, val purchasedOn: String)
@Serializable data class SupplierPaymentRequest(val vendorId: String, val supplierName: String? = null, val amount: Double,
                                                val paidOn: String, val reference: String? = null)
@Serializable data class SupplierTermsRequest(val vendorId: String, val supplierName: String? = null, val cycle: String,
                                              val anchorDate: String? = null)
