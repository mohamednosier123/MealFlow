package com.app.mealflow.core.network

import kotlinx.serialization.Serializable

// Office Services. Amounts arrive as JSON numbers with two decimals; the server is the only place a price or a balance is worked out.

@Serializable data class OfficeSettingsDto(
    val enabled: Boolean = false, val payLaterEnabled: Boolean = true, val payImmediatelyEnabled: Boolean = true,
    val settlementPeriod: String = "WEEKLY", val weekStart: String = "SATURDAY", val defaultCreditLimit: Double? = null,
    val expectedPrepMinutes: Int = 60, val allowCashToProvider: Boolean = true, val allowCreditWeek: Boolean = true, val allowCreditMonth: Boolean = false,
    val platformRateCompany: Double? = null, val platformRateProvider: Double? = null,
)
@Serializable data class OfficeSettingsRequest(
    val enabled: Boolean, val payLaterEnabled: Boolean, val payImmediatelyEnabled: Boolean, val settlementPeriod: String, val weekStart: String = "SATURDAY", val defaultCreditLimit: Double? = null,
    val expectedPrepMinutes: Int? = null, val allowCashToProvider: Boolean? = null, val allowCreditWeek: Boolean? = null, val allowCreditMonth: Boolean? = null,
    val platformRateCompany: Double? = null, val platformRateProvider: Double? = null,
)
@Serializable data class OfficeLocationDto(val id: String, val parentId: String? = null, val name: String, val path: String = "", val kind: String = "AREA")
@Serializable data class OfficeLocationRequest(val parentId: String? = null, val name: String, val kind: String = "AREA")
@Serializable data class OfficeCategoryDto(val id: String, val name: String, val sortOrder: Int = 0)
@Serializable data class OfficeCategoryRequest(val name: String)
@Serializable data class OfficeProductDto(
    val id: String, val categoryId: String, val categoryName: String = "", val name: String, val description: String? = null, val price: Double,
    val imageUrl: String? = null, val available: Boolean = true, val inStock: Boolean = true, val madeToOrder: Boolean = false, val free: Boolean = false,
)
@Serializable data class OfficeManagedProductDto(
    val id: String, val categoryId: String, val categoryName: String = "", val name: String, val description: String? = null, val price: Double, val imageUrl: String? = null,
    val available: Boolean = true, val trackStock: Boolean = true, val madeToOrder: Boolean = false, val stockQty: Int = 0, val minStock: Int = 0, val lowStock: Boolean = false,
    val free: Boolean = false,
)
@Serializable data class OfficeProductRequest(val categoryId: String, val name: String, val price: Double, val stockQty: Int = 0, val minStock: Int = 0, val madeToOrder: Boolean = false, val free: Boolean = false)
@Serializable data class OfficeProductPatch(val price: Double? = null, val available: Boolean? = null, val free: Boolean? = null)
@Serializable data class OfficeStockRequest(val delta: Int, val reason: String)

@Serializable data class OfficeItemRequest(val productId: String, val quantity: Int)
@Serializable data class OfficePlaceOrderRequest(
    val items: List<OfficeItemRequest>, val locationId: String, val locationNote: String? = null, val paymentMethod: String, val creditTerm: String? = null, val note: String? = null, val idempotencyKey: String,
)
@Serializable data class OfficeOrderItemDto(val productId: String, val name: String, val unitPrice: Double, val quantity: Int, val lineTotal: Double, val free: Boolean = false)
@Serializable data class OfficeEventDto(val from: String? = null, val to: String, val at: String)
@Serializable data class OfficeOrderDto(
    val id: String, val employeeId: String, val employeeName: String = "", val status: String, val paymentMethod: String, val subtotal: Double = 0.0, val total: Double = 0.0,
    val note: String? = null, val locationId: String = "", val locationName: String = "", val locationNote: String? = null, val rejectReason: String? = null, val createdAt: String,
    val acceptedAt: String? = null, val readyAt: String? = null, val deliveredAt: String? = null, val items: List<OfficeOrderItemDto> = emptyList(), val events: List<OfficeEventDto> = emptyList(),
    val deliveryPhotoUrl: String? = null, val collectedAmount: Double? = null, val collectedAt: String? = null, val dueDate: String? = null,
)
@Serializable data class OfficeReasonRequest(val reason: String? = null)
/** Money the office boy collected for something that was cancelled: he gives it back, with the reason on record. */
@Serializable data class OfficeRefundCreditRequest(val reason: String? = null)

@Serializable data class OfficeCreateRequest(
    val name: String, val description: String? = null, val quantity: Int, val note: String? = null, val locationId: String, val locationNote: String? = null, val paymentMethod: String, val idempotencyKey: String,
)
@Serializable data class OfficeQuotationDto(val id: String, val version: Int, val total: Double, val note: String? = null, val status: String, val proposedAt: String? = null, val decidedAt: String? = null,
    /** The substitute item this price comes with, so two prices that offer different things read as two choices. */
    val alternative: String? = null)
@Serializable data class OfficeRequestDto(
    val id: String, val employeeId: String, val employeeName: String = "", val name: String, val description: String? = null, val quantity: Int = 1, val photoUrl: String? = null, val note: String? = null,
    val locationId: String = "", val locationName: String = "", val locationNote: String? = null, val paymentMethod: String, val status: String, val rejectReason: String? = null,
    val alternative: String? = null, val approvedTotal: Double? = null, val createdAt: String, val deliveredAt: String? = null,
    val quotations: List<OfficeQuotationDto> = emptyList(), val events: List<OfficeEventDto> = emptyList(),
    val expectedMinutes: Int? = null, val expectedAt: String? = null, val free: Boolean = false,
    /** How the office boy paid the supplier: CASH or DEFERRED, and null until he has bought it. */
    val purchasePaymentMethod: String? = null,
)
@Serializable data class OfficeApproveRequest(val quotationId: String)
@Serializable data class OfficeQuotationRequest(val total: Double, val note: String? = null, val alternative: String? = null)
@Serializable data class OfficeUnavailableRequest(val reason: String? = null, val alternative: String? = null)
@Serializable data class OfficeReadyRequest(val finalTotal: Double? = null)
/** What the office boy paid the supplier with: cash out of his pocket, or on the company's account. */
@Serializable data class OfficePurchaseRequest(val paymentMethod: String)
@Serializable data class OfficeHandoverRequest(val photoUrl: String? = null, val collectedAmount: Double? = null)
@Serializable data class OfficeReviewRequest(val expectedMinutes: Int? = null)
@Serializable data class OfficeCreditDto(
    val id: String, val employeeId: String = "", val employeeName: String = "", val providerEmployeeId: String = "", val providerName: String = "",
    /** A line points at a catalogue order or at a request, so both ids can be absent; the source says which one it is. */
    val orderId: String? = null, val requestId: String? = null, val source: String = "ORDER", val title: String? = null,
    val amount: Double = 0.0, val dueDate: String? = null, val status: String = "DUE", val paidAt: String? = null, val overdue: Boolean = false,
    /** The office boy took the money and the thing never happened: [refundDue] is the row he still has to answer for. */
    val refundedAt: String? = null, val refundReason: String? = null, val refundDue: Boolean = false,
)
/** One row of numbers for the office boy, so no two screens can disagree about the same money. */
@Serializable data class OfficeProviderSummaryDto(
    val cash: Double = 0.0, val week: Double = 0.0, val salaryDeferred: Double = 0.0, val owedTotal: Double = 0.0,
    val inHand: Double = 0.0, val givenBack: Double = 0.0,
)
/** The money the office boy has given back to employees: the mirror of what one employee got back. */
@Serializable data class OfficeRefundedToEmployeesDto(val total: Double = 0.0, val count: Int = 0, val rows: List<OfficeCreditDto> = emptyList())
@Serializable data class OfficeMyCreditDto(val outstanding: Double = 0.0, val nextDueDate: String? = null, val rows: List<OfficeCreditDto> = emptyList(), val refundedToMe: Double = 0.0)
@Serializable data class OfficeImportFileRequest(val filename: String, val contentBase64: String)
@Serializable data class OfficeImportProductRow(val row: Int = 0, val name: String = "", val price: Double? = null, val category: String = "", val stock: Int? = null, val free: Boolean = false, val error: String? = null)
@Serializable data class OfficeImportProductPreview(val total: Int = 0, val ready: Int = 0, val rows: List<OfficeImportProductRow> = emptyList())
@Serializable data class OfficeImportEmployeeRow(val row: Int = 0, val fullName: String = "", val email: String = "", val department: String = "", val temporaryPassword: String? = null, val error: String? = null)
@Serializable data class OfficeImportEmployeePreview(val total: Int = 0, val ready: Int = 0, val rows: List<OfficeImportEmployeeRow> = emptyList())
@Serializable data class OfficeImportResult(val created: Int = 0, val updated: Int = 0, val skipped: Int = 0, val errors: List<String> = emptyList())
@Serializable data class OfficeReportDayDto(val day: String = "", val orders: Int = 0, val sales: Double = 0.0)
@Serializable data class OfficeReportLineDto(val category: String = "", val product: String = "", val quantity: Int = 0, val sales: Double = 0.0)
@Serializable data class OfficeReportMovementDto(val product: String = "", val reason: String = "", val delta: Int = 0, val balanceAfter: Int = 0, val at: String? = null)
@Serializable data class OfficeReportLowStockDto(val productId: String = "", val product: String = "", val stockQty: Int = 0, val minStock: Int = 0)
@Serializable data class OfficeReportBalanceDto(val employeeId: String = "", val fullName: String = "", val balance: Double = 0.0)
@Serializable data class OfficeReportCollectionDto(val day: String = "", val collected: Double = 0.0, val payments: Int = 0)
@Serializable data class OfficeReportProviderDto(val employeeId: String = "", val fullName: String = "", val completed: Int = 0, val cancelled: Int = 0, val rejected: Int = 0,
    /** The things the company gives away that he handed to employees, and what employees took on the company's tab. */
    val companyFreeItems: Int = 0, val companyDeferred: Double = 0.0, val avgPrepMinutes: Double? = null, val avgDeliveryMinutes: Double? = null)
@Serializable data class OfficeReportRequestsDto(val total: Int = 0, val delivered: Int = 0, val rejectedOrUnavailable: Int = 0, val cancelled: Int = 0, val open: Int = 0, val fulfilmentRate: Double? = null)
@Serializable data class OfficeReportDto(
    val from: String = "", val to: String = "",
    val salesByDay: List<OfficeReportDayDto> = emptyList(), val salesByCategory: List<OfficeReportLineDto> = emptyList(),
    val topProducts: List<OfficeReportLineDto> = emptyList(), val inventoryMovements: List<OfficeReportMovementDto> = emptyList(),
    val lowStock: List<OfficeReportLowStockDto> = emptyList(), val outstandingBalances: List<OfficeReportBalanceDto> = emptyList(),
    val collections: List<OfficeReportCollectionDto> = emptyList(), val providers: List<OfficeReportProviderDto> = emptyList(),
    val requests: OfficeReportRequestsDto = OfficeReportRequestsDto(),
)
@Serializable data class OfficeFeeDto(val id: String, val side: String = "", val refType: String = "", val refId: String = "", val baseAmount: Double = 0.0, val rate: Double = 0.0, val feeAmount: Double = 0.0, val createdAt: String? = null)
@Serializable data class OfficeFeeReportDto(
    val companyBase: Double = 0.0, val companyFee: Double = 0.0, val providerBase: Double = 0.0, val providerFee: Double = 0.0, val rows: List<OfficeFeeDto> = emptyList(),
)
@Serializable data class OfficeReimbursementDto(
    val id: String, val providerEmployeeId: String = "", val providerName: String = "", val requestId: String? = null,
    val amount: Double = 0.0, val status: String = "DUE", val createdAt: String? = null, val settledAt: String? = null,
)

@Serializable data class OfficeAccountDto(
    val employeeId: String = "", val employeeName: String = "", val balance: Double = 0.0, val totalPurchases: Double = 0.0, val totalPaid: Double = 0.0, val totalRefunded: Double = 0.0,
    val remaining: Double = 0.0, val overdue: Double = 0.0, val creditLimit: Double? = null, val availableCredit: Double? = null, val exposure: Double = 0.0,
    val periodStart: String = "", val periodEnd: String = "", val settlementPeriod: String = "WEEKLY",
)
@Serializable data class OfficeEntryDto(val id: String, val kind: String, val amount: Double, val refType: String? = null, val refId: String? = null, val memo: String? = null, val at: String)
@Serializable data class OfficeStatementDto(
    val period: String, val start: String, val end: String, val openingBalance: Double = 0.0, val charges: Double = 0.0, val payments: Double = 0.0, val refunds: Double = 0.0,
    val closingBalance: Double = 0.0, val outstandingFromPeriod: Double = 0.0, val entries: List<OfficeEntryDto> = emptyList(),
)
@Serializable data class OfficeAccountRowDto(val employeeId: String, val fullName: String, val balance: Double = 0.0, val overdue: Double = 0.0)
@Serializable data class OfficeSettlementRowDto(
    val employeeId: String = "", val fullName: String = "", val charged: Double = 0.0, val paid: Double = 0.0, val refunded: Double = 0.0, val balance: Double = 0.0,
)
@Serializable data class OfficeSettlementDto(
    val period: String = "WEEKLY", val start: String = "", val end: String = "", val totalCharged: Double = 0.0, val totalPaid: Double = 0.0,
    val totalOutstanding: Double = 0.0, val employees: List<OfficeSettlementRowDto> = emptyList(),
)
@Serializable data class OfficePaymentRequest(val amount: Double, val method: String, val reference: String? = null, val idempotencyKey: String)
@Serializable data class OfficePaymentResultDto(val paymentId: String = "", val amount: Double = 0.0, val replay: Boolean = false, val balanceAfter: Double = 0.0)
@Serializable data class OfficePerformanceDto(
    val completed: Int = 0, val avgPrepMinutes: Double? = null, val avgDeliveryMinutes: Double? = null, val cancelled: Int = 0,
    /** The items the company gives away that he handed over, and what employees took on the company's tab. */
    val companyFreeItems: Int = 0, val companyDeferred: Double = 0.0,
)
/** The office boy's own money, from its own answer: his sales and what people still owe him for them. */
@Serializable data class OfficeMySalesDto(val totalSales: Double = 0.0, val outstandingCollections: Double = 0.0, val orders: Int = 0)
@Serializable data class OfficeProviderDto(val employeeId: String, val fullName: String, val active: Boolean = false, val locationIds: List<String> = emptyList())
@Serializable data class OfficeProviderRequest(val active: Boolean, val locationIds: List<String> = emptyList())

// ---- coffee and water contracts: the company buys the pantry's coffee and water by the month, the employee buys nothing

@Serializable data class OfficeSubscriptionDto(
    val id: String, val productId: String = "", val product: String = "", val vendorName: String = "", val quantity: Int = 0, val unitPrice: Double = 0.0,
    val monthlyValue: Double = 0.0, val deliveryDay: Int = 1, val locationId: String = "", val locationName: String = "", val providerEmployeeId: String? = null,
    val providerName: String? = null, val status: String = "ACTIVE", val startsOn: String = "", val endsOn: String? = null, val nextDeliveryOn: String? = null, val note: String? = null,
)
@Serializable data class OfficeSubscriptionRequest(
    val productId: String, val vendorName: String, val quantity: Int, val unitPrice: Double, val deliveryDay: Int, val locationId: String,
    val providerEmployeeId: String? = null, val note: String? = null, val startsOn: String? = null, val endsOn: String? = null,
)
@Serializable data class OfficeSubscriptionPatch(
    val vendorName: String? = null, val quantity: Int? = null, val unitPrice: Double? = null, val deliveryDay: Int? = null,
    val providerEmployeeId: String? = null, val note: String? = null, val status: String? = null, val endsOn: String? = null,
)
@Serializable data class OfficeSubscriptionDeliveryDto(
    val id: String, val subscriptionId: String = "", val product: String = "", val vendorName: String = "", val month: String = "", val dueOn: String = "",
    val status: String = "OPEN", val orderedQuantity: Int = 0, val deliveredQuantity: Int? = null, val unitPrice: Double = 0.0, val invoicedAmount: Double? = null,
    val invoiceId: String? = null, val invoiceNumber: String? = null, val invoiceStatus: String? = null, val photoUrl: String? = null, val note: String? = null,
    val confirmedBy: String? = null, val confirmedAt: String? = null, val locationName: String = "",
)
@Serializable data class OfficeSubscriptionConfirmRequest(val deliveredQuantity: Int, val photoUrl: String? = null, val note: String? = null)
@Serializable data class OfficeSubscriptionInvoiceDto(
    val id: String, val number: String = "", val product: String = "", val vendorName: String = "", val month: String = "", val issuedOn: String = "",
    val amount: Double = 0.0, val status: String = "ISSUED", val paidAt: String? = null,
)
@Serializable data class OfficeSubscriptionPayRequest(val method: String = "TRANSFER", val reference: String? = null)
@Serializable data class OfficeCompanyAccountEntryDto(val id: String, val kind: String = "", val amount: Double = 0.0, val memo: String? = null, val at: String = "")
@Serializable data class OfficeCompanyAccountDto(val balance: Double = 0.0, val invoiced: Double = 0.0, val paid: Double = 0.0, val entries: List<OfficeCompanyAccountEntryDto> = emptyList())
