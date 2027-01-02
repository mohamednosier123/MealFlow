package com.app.mealflow.core.data

import com.app.mealflow.core.network.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody

/** Office Services calls plus the shopping cart (kept in memory: a half-filled cart is not worth saving). */
class OfficeRepository(private val api: ApiService) {

    data class CartLine(val product: OfficeProductDto, val quantity: Int)

    private val _cart = MutableStateFlow<Map<String, CartLine>>(emptyMap())
    val cart: StateFlow<Map<String, CartLine>> = _cart

    fun quantityOf(productId: String) = _cart.value[productId]?.quantity ?: 0

    fun setQuantity(product: OfficeProductDto, quantity: Int) {
        _cart.update { c -> if (quantity <= 0) c - product.id else c + (product.id to CartLine(product, quantity.coerceAtMost(100))) }
    }

    fun clearCart() { _cart.value = emptyMap() }

    // ---- settings and catalogue
    suspend fun settings() = api.officeSettings()
    suspend fun saveSettings(r: OfficeSettingsRequest) = api.saveOfficeSettings(r)
    suspend fun locations() = api.officeLocations()
    suspend fun createLocation(name: String, parentId: String?) = api.createOfficeLocation(OfficeLocationRequest(parentId, name))
    suspend fun categories() = api.officeCategories()
    suspend fun createCategory(name: String) = api.createOfficeCategory(OfficeCategoryRequest(name))
    suspend fun products(categoryId: String? = null, q: String? = null) = api.officeProducts(categoryId, q?.ifBlank { null })

    // ---- orders
    suspend fun placeOrder(locationId: String, locationNote: String?, method: String, note: String?, key: String, creditTerm: String? = null): OfficeOrderDto {
        val lines = _cart.value.values.map { OfficeItemRequest(it.product.id, it.quantity) }
        val order = api.placeOfficeOrder(OfficePlaceOrderRequest(lines, locationId, locationNote?.ifBlank { null }, method, creditTerm, note?.ifBlank { null }, key))
        clearCart()
        return order
    }
    suspend fun myOrders() = api.myOfficeOrders()
    suspend fun order(id: String) = api.officeOrder(id)
    suspend fun cancelOrder(id: String) = api.cancelOfficeOrder(id, OfficeReasonRequest())
    suspend fun receiveOrder(id: String) = api.receiveOfficeOrder(id)

    // ---- credit with the office boy
    suspend fun myCredit() = api.myOfficeCredit()
    suspend fun providerCredit() = api.providerOfficeCredit()
    suspend fun markCreditPaid(id: String) = api.markOfficeCreditPaid(id)
    suspend fun refundCredit(id: String, reason: String?) = api.refundOfficeCredit(id, com.app.mealflow.core.network.OfficeRefundCreditRequest(reason))
    suspend fun returnRequest(id: String, reason: String) = api.returnOfficeRequest(id, OfficeReasonRequest(reason))
    suspend fun refundedCredit() = api.refundedOfficeCredit()
    suspend fun providerSummary() = api.providerOfficeSummary()
    /** His own suppliers: what he bought with his money, what he paid, and the day he settles next. */
    suspend fun supplierAccounts() = api.supplierAccounts()
    suspend fun supplierEntries(id: String) = api.supplierEntries(id)
    suspend fun addSupplierPurchase(vendorId: String, item: String, amount: Double, on: String) =
        api.addSupplierPurchase(SupplierPurchaseRequest(vendorId, null, item, amount, on))
    suspend fun addSupplierPayment(vendorId: String, amount: Double, on: String, reference: String?) =
        api.addSupplierPayment(SupplierPaymentRequest(vendorId, null, amount, on, reference))
    suspend fun setSupplierTerms(vendorId: String, cycle: String) =
        api.setSupplierTerms(SupplierTermsRequest(vendorId, null, cycle, null))
    suspend fun reimbursements() = api.officeReimbursements()
    suspend fun settleReimbursement(id: String) = api.settleOfficeReimbursement(id)
    suspend fun platformFees(from: String? = null, to: String? = null) = api.officePlatformFees(from, to)
    suspend fun report(from: String? = null, to: String? = null) = api.officeReport(from, to)

    // ---- onboarding by spreadsheet
    suspend fun previewProductImport(r: com.app.mealflow.core.network.OfficeImportFileRequest) = api.previewProductsImport(r)
    suspend fun commitProductImport(r: com.app.mealflow.core.network.OfficeImportFileRequest) = api.commitProductsImport(r)
    suspend fun previewEmployeeImport(r: com.app.mealflow.core.network.OfficeImportFileRequest) = api.previewEmployeesImport(r)
    suspend fun commitEmployeeImport(r: com.app.mealflow.core.network.OfficeImportFileRequest) = api.commitEmployeesImport(r)

    // ---- maintenance: a procurement flow for the company, admin only
    suspend fun maintenance(status: String? = null) = api.maintenanceRequests(status)
    suspend fun createMaintenance(r: com.app.mealflow.core.network.MaintenanceCreateRequest) = api.createMaintenance(r)
    /** The coordinator (or an administrator) hands the request to a registered vendor on a chosen visit date. */
    suspend fun maintenanceAssign(id: String, vendorId: String, visitAt: String) =
        api.maintenanceAssign(id, com.app.mealflow.core.network.MaintenanceAssignRequest(vendorId, visitAt))
    /** The assigned vendor says no; the request keeps its visit date and waits for another vendor. */
    suspend fun maintenanceDecline(id: String, reason: String?) =
        api.maintenanceDecline(id, com.app.mealflow.core.network.MaintenanceReasonRequest(reason?.ifBlank { null }))

    /** The company refuses the request with its reason. The server keeps the reason on the record. */
    suspend fun maintenanceReject(id: String, reason: String) =
        api.maintenanceReject(id, com.app.mealflow.core.network.MaintenanceReasonRequest(reason.trim()))
    /** The vendor sends the price. */
    suspend fun maintenanceQuote(id: String, amount: Double, note: String?, reason: String? = null, inspectionFee: Double? = null) =
        api.maintenanceQuote(id, com.app.mealflow.core.network.MaintenanceQuoteRequest(amount, note?.ifBlank { null }, reason?.ifBlank { null }, inspectionFee))
    suspend fun maintenanceSelectOffer(id: String, offerId: String) = api.maintenanceSelectOffer(id, offerId)

    suspend fun maintenanceApprovePrice(id: String) = api.maintenanceApprovePrice(id)
    /** The vendor finished: the after photo is the proof. */
    suspend fun maintenanceComplete(id: String, photoUrl: String?) =
        api.maintenanceComplete(id, com.app.mealflow.core.network.MaintenanceCompleteRequest(photoUrl?.ifBlank { null }))
    suspend fun maintenanceConfirm(id: String) = api.maintenanceConfirm(id)
    suspend fun maintenancePaid(id: String) = api.maintenancePaid(id)
    suspend fun uploadPhoto(bytes: ByteArray) = api.uploadImage(bytes.toRequestBody("image/jpeg".toMediaType())).url
    suspend fun deliverWithHandover(id: String, photoUrl: String?, collected: Double?) = api.providerDeliverOrder(id, OfficeHandoverRequest(photoUrl?.ifBlank { null }, collected))
    suspend fun closeRequest(id: String, reason: String?) = api.closeOfficeRequest(id, OfficeReasonRequest(reason?.ifBlank { null }))
    suspend fun markRequestFree(id: String) = api.markOfficeRequestFree(id)

    // ---- requests
    suspend fun createRequest(r: OfficeCreateRequest) = api.createOfficeRequest(r)
    suspend fun myRequests() = api.myOfficeRequests()

    /** Every employee's office order and product request, the list the office boy works from. */
    suspend fun allOrders(status: String? = null) = api.providerOfficeOrders(status)
    suspend fun allRequests(status: String? = null) = api.providerOfficeRequests(status)
    suspend fun request(id: String) = api.officeRequest(id)
    suspend fun approvePrice(id: String, quotationId: String) = api.approveOfficePrice(id, OfficeApproveRequest(quotationId))
    suspend fun declinePrice(id: String, reason: String?) = api.declineOfficePrice(id, OfficeReasonRequest(reason?.ifBlank { null }))
    suspend fun cancelRequest(id: String) = api.cancelOfficeRequest(id, OfficeReasonRequest())
    suspend fun receiveRequest(id: String) = api.receiveOfficeRequest(id)

    // ---- the employee's tab
    suspend fun account() = api.officeAccount()
    suspend fun transactions() = api.officeTransactions()
    suspend fun statement(period: String) = api.officeStatement(period)

    // ---- office staff
    suspend fun providerOrders(status: String? = null) = api.providerOfficeOrders(status)
    suspend fun orderAction(id: String, action: String, reason: String? = null) = api.providerOrderAction(id, action, OfficeReasonRequest(reason?.ifBlank { null }))
    suspend fun providerRequests(status: String? = null) = api.providerOfficeRequests(status)
    suspend fun quote(id: String, total: Double, note: String?) = api.providerQuote(id, OfficeQuotationRequest(total, note?.ifBlank { null }))
    suspend fun unavailable(id: String, reason: String?, alternative: String?) = api.providerUnavailable(id, OfficeUnavailableRequest(reason?.ifBlank { null }, alternative?.ifBlank { null }))
    suspend fun rejectRequest(id: String, reason: String?) = api.providerRejectRequest(id, OfficeReasonRequest(reason?.ifBlank { null }))
    suspend fun markReady(id: String, finalTotal: Double?) = api.providerReady(id, OfficeReadyRequest(finalTotal))
    suspend fun requestAction(id: String, action: String, purchasePayment: String? = null) =
        api.providerRequestAction(id, action, purchasePayment?.let { com.app.mealflow.core.network.OfficePurchaseRequest(it) })
    suspend fun inventory() = api.officeInventory()
    suspend fun createProduct(r: OfficeProductRequest) = api.createOfficeProduct(r)
    suspend fun patchProduct(id: String, price: Double?, available: Boolean?) = api.patchOfficeProduct(id, OfficeProductPatch(price, available))
    suspend fun changeStock(id: String, delta: Int, reason: String) = api.changeOfficeStock(id, OfficeStockRequest(delta, reason))
    suspend fun accounts() = api.providerOfficeAccounts()
    suspend fun settlements(period: String) = api.officeSettlements(period)
    suspend fun employeeAccount(employeeId: String) = api.officeEmployeeAccount(employeeId)
    suspend fun employeeStatement(employeeId: String, period: String) = api.officeEmployeeStatement(employeeId, period)
    suspend fun collect(employeeId: String, amount: Double, method: String, reference: String?, key: String) =
        api.collectOfficePayment(employeeId, OfficePaymentRequest(amount, method, reference?.ifBlank { null }, key))
    suspend fun performance() = api.officePerformance()
    suspend fun mySales() = api.officeMySales()
    suspend fun providers() = api.officeProviders()
    suspend fun setProvider(employeeId: String, active: Boolean, locationIds: List<String>) = api.setOfficeProvider(employeeId, OfficeProviderRequest(active, locationIds))
    // ---- coffee and water contracts
    suspend fun subscriptions(status: String? = null) = api.officeSubscriptions(status)
    suspend fun createSubscription(r: OfficeSubscriptionRequest) = api.createOfficeSubscription(r)
    suspend fun patchSubscription(id: String, r: OfficeSubscriptionPatch) = api.patchOfficeSubscription(id, r)
    suspend fun raiseSubscription(id: String) = api.raiseOfficeSubscription(id)
    suspend fun cancelSubscription(id: String, reason: String?) = api.cancelOfficeSubscription(id, OfficeReasonRequest(reason?.ifBlank { null }))
    suspend fun subscriptionDeliveries(status: String? = null) = api.officeSubscriptionDeliveries(status)
    suspend fun subscriptionInvoices(status: String? = null) = api.officeSubscriptionInvoices(status)
    suspend fun paySubscriptionInvoice(id: String, method: String, reference: String?) = api.payOfficeSubscriptionInvoice(id, OfficeSubscriptionPayRequest(method, reference?.ifBlank { null }))
    suspend fun companyAccount() = api.officeCompanyAccount()
    suspend fun mySubscriptionDeliveries(status: String? = null) = api.providerSubscriptionDeliveries(status)
    suspend fun confirmSubscriptionDelivery(id: String, quantity: Int, photoUrl: String?, note: String?) =
        api.confirmSubscriptionDelivery(id, OfficeSubscriptionConfirmRequest(quantity, photoUrl?.ifBlank { null }, note?.ifBlank { null }))
    suspend fun skipSubscriptionDelivery(id: String, reason: String?) = api.skipSubscriptionDelivery(id, OfficeReasonRequest(reason?.ifBlank { null }))
    // ---- office stock bought from a registered supplier, settled in the supplies settlement
    suspend fun recordSuppliesPurchase(vendorId: String, amount: String, item: String?) =
        api.recordSuppliesPurchase(SuppliesPurchaseRequest(vendorId = vendorId, amount = amount, item = item?.ifBlank { null }))
    suspend fun recordMySuppliesPurchase(amount: String, item: String?) =
        api.recordMySuppliesPurchase(SuppliesPurchaseRequest(amount = amount, item = item?.ifBlank { null }))
    suspend fun suppliesPurchases(vendorId: String? = null) = api.suppliesPurchases(vendorId)
    suspend fun mySuppliesPurchases() = api.mySuppliesPurchases()
}
