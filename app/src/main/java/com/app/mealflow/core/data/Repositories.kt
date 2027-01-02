package com.app.mealflow.core.data

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.toRequestBody
import com.app.mealflow.core.network.*
import java.util.UUID
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import retrofit2.HttpException

data class HomeData(val me: EmployeeDto?, val wallet: WalletDto?, val recentOrders: List<OrderDto>)

class AuthRepository(
    private val api: ApiService,
    private val store: SessionStore,
    private val onAccountChanged: suspend () -> Unit = {},
) {
    val session = store.session

    suspend fun login(email: String, password: String) {
        val r = api.login(LoginRequest(email.trim(), password))
        val previous = store.lastUserId()
        if (previous != null && previous != r.userId) onAccountChanged()
        store.setLastUserId(r.userId)
        store.save(r.token, r.roles, r.refreshToken)
    }

    suspend fun refresh(): Boolean {
        val current=store.session.first() ?: return false
        val refresh=current.refreshToken ?: return false
        return try {
            val next=api.refresh(RefreshRequest(refresh))
            store.save(next.token,next.roles,next.refreshToken)
            true
        } catch (_: Exception) { store.clear(); false }
    }
    suspend fun logout() {
        val refresh=store.session.first()?.refreshToken
        try { if(!refresh.isNullOrBlank()) api.logout(LogoutRequest(refresh)) } finally { store.clear() }
    }
    suspend fun forgotPassword(email: String)=api.forgotPassword(ForgotPasswordRequest(email.trim()))
    suspend fun resetPassword(token: String,password: String)=api.resetPassword(ResetPasswordRequest(token,password))

    /** Platform administrators have no employee profile: that is a normal state, not an error. */
    suspend fun home(): HomeData {
        val me = try { api.me() } catch (e: HttpException) { if (e.code() == 404) null else throw e }
        if (me == null) return HomeData(null, null, emptyList())
        return coroutineScope {
            val wallet = async { api.wallet() }
            val orders = async { api.myOrders(0, 3) }
            HomeData(me, wallet.await(), orders.await())
        }
    }

    suspend fun me(): EmployeeDto? = try { api.me() } catch (e: HttpException) { if (e.code() == 404) null else throw e }
}

class CatalogRepository(private val api: ApiService,private val cache: CatalogCache) {
    /**
     * True when the last vendor list came from the saved cache because the call failed. The restaurant list reads
     * it to say so: a cached delivery fee sitting next to a live one is how a person stops trusting every price.
     */
    @Volatile var vendorsFromCache: Boolean = false
        private set

    suspend fun vendors(): List<VendorDto> = try {
        val items=api.vendors()
        cache.saveVendors(items)
        vendorsFromCache = false
        items
    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
      catch (e: Exception) {
          val saved = cache.loadVendors()
          vendorsFromCache = saved != null
          saved ?: throw e
      }
    suspend fun menu(vendorId: String): MenuDto = try {
        val menu=api.menu(vendorId)
        cache.saveMenu(vendorId,menu)
        menu
    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
      catch (e: Exception) { cache.loadMenu(vendorId) ?: throw e }

    /** Sizes, add-ons and choices of one item. Empty for a plain item. Never cached: availability and price deltas must be fresh. */
    suspend fun itemOptions(itemId: String): List<OptionGroupDto> = api.itemOptions(itemId)
}

class WalletRepository(private val api: ApiService) {
    suspend fun wallet() = api.wallet()
    suspend fun ledger(page: Int, size: Int = 20) = api.ledger(page, size)
}

class OrderRepository(private val api: ApiService) {
    fun offlineRequest(cart: CartState, note: String?, deliveryNote: String? = null, lat: Double? = null,
                       lon: Double? = null, scheduledFor: String? = null) = PlaceOrderRequest(
        vendorId = requireNotNull(cart.vendor).id,
        lines = cart.lines.map { OrderLineRequest(it.item.id, it.quantity, it.optionIds) },
        note = note?.takeIf { it.isNotBlank() },
        deliveryLatitude = lat,
        deliveryLongitude = lon,
        deliveryNote = deliveryNote?.takeIf { it.isNotBlank() },
        scheduledFor = scheduledFor,
    )

    suspend fun quote(cart: CartState) = api.quote(offlineRequest(cart, null))

    /** The key makes a retry (for example after a dropped connection) return the same order instead of charging twice. */
    suspend fun place(cart: CartState, note: String?, idempotencyKey: String = UUID.randomUUID().toString(),
                      deliveryNote: String? = null, lat: Double? = null, lon: Double? = null, scheduledFor: String? = null) =
        api.placeOrder(offlineRequest(cart, note, deliveryNote, lat, lon, scheduledFor), idempotencyKey)
    suspend fun placeQueued(request: PlaceOrderRequest, idempotencyKey: String) = api.placeOrder(request,idempotencyKey)

    suspend fun mine(page: Int = 0, size: Int = 30) = api.myOrders(page, size)
    suspend fun order(id: String) = api.order(id)
    suspend fun cancel(id: String) = api.cancelMine(id)

    /**
     * Changes an order's lines before its cutoff. The server re-prices it and refuses once the cutoff has passed,
     * which is why the screen asks this repository rather than deciding on its own.
     */
    /** The employee's own statement for restaurant orders: every order, what the company covered and what he paid. */
    suspend fun statement(from: String?, to: String?) = api.ordersStatement(from, to)

    /**
     * A restaurant cancelling after preparation has started. The order is not deleted: it is closed as cancelled with
     * the reason and who did it, and the server unwinds the allowance, the deferred amount and the cash.
     */
    suspend fun vendorCancel(id: String, reason: String) = api.vendorCancelOrder(id, VendorCancelRequest(reason))

    suspend fun updateLines(id: String, lines: List<OrderLineRequest>, note: String? = null) =
        api.updateOrderLines(id, UpdateOrderLinesRequest(lines, note))

    /** Turns the order into a shared one (same items) so colleagues can add theirs. */
    suspend fun share(id: String) = api.shareOrder(id)
    suspend fun all(status: String?) = api.allOrders(status, 0, 50)
    suspend fun action(id: String, action: String, reason: String? = null) =
        api.orderAction(id, action, reason?.takeIf { it.isNotBlank() }?.let { com.app.mealflow.core.network.OrderActionRequest(it) })

    /** The kitchen's answer to an employee's cancel request: accept cancels the order, reject lets it run. */
    suspend fun decideCancelRequest(id: String, accept: Boolean) = api.decideCancelRequest(id, if (accept) "accept" else "reject")
}

class AdminRepository(private val api: ApiService) {
    /** Sends the chosen picture's bytes and returns the path the item should point at. */
    suspend fun uploadImage(bytes: ByteArray, mimeType: String): String {
        val type = mimeType.toMediaTypeOrNull() ?: "image/jpeg".toMediaType()
        val body = bytes.toRequestBody(type)
        return api.uploadImage(body).url
    }

    suspend fun createOptionGroup(itemId: String, name: String, multi: Boolean, required: Boolean, maxSelect: Int) =
        api.createOptionGroup(itemId, CreateOptionGroupRequest(name, multi, required, if (required) 1 else 0, if (multi) maxSelect else 1))
    suspend fun createOption(groupId: String, name: String, priceDelta: String) = api.createOption(groupId, CreateOptionRequest(name, priceDelta))
    suspend fun deleteOptionGroup(groupId: String) = api.deleteOptionGroup(groupId)
    suspend fun employees() = api.employees()
    suspend fun setEmployeeActive(id: String, active: Boolean) = api.setEmployeeActive(id, EmployeeActiveRequest(active))
    suspend fun drivers() = api.drivers()
    suspend fun departments() = api.departments()
    suspend fun addEmployee(r: AddEmployeeRequest) = api.addEmployee(r)
    suspend fun addDepartment(name: String) = api.addDepartment(NameRequest(name))
    suspend fun policies() = api.policies()
    suspend fun createPolicy(r: CreatePolicyRequest) = api.createPolicy(r)
    suspend fun deactivatePolicy(id: String) = api.deactivatePolicy(id)
    suspend fun setCompanyAllowance(r: AllowanceRequest) = api.setCompanyAllowance(r)
    suspend fun allowanceSettings() = api.allowanceSettings()
    suspend fun employeeWallet(id: String) = api.employeeWallet(id)
    suspend fun employeeOrders(id: String) = api.employeeOrders(id)
    suspend fun setAllowanceSettings(r: com.app.mealflow.core.network.AllowanceSettingsDto) = api.setAllowanceSettings(r)
    suspend fun setVendorPhone(id: String, phone: String?) = api.setVendorPhone(id, PhoneRequest(phone))
    suspend fun setVendorPrepMinutes(id: String, minutes: Int?) = api.setVendorPrepMinutes(id, PrepMinutesRequest(minutes))
    suspend fun createVendor(r: CreateVendorRequest) = api.createVendor(r)
    suspend fun vendorManagers(vendorId: String) = api.vendorManagers(vendorId)
    suspend fun addVendorManager(vendorId: String, employeeId: String) = api.addVendorManager(vendorId, VendorManagerRequest(employeeId))
    suspend fun removeVendorManager(vendorId: String, employeeId: String) = api.removeVendorManager(vendorId, employeeId)
    suspend fun setVendorActive(id: String, active: Boolean) = api.setVendorActive(id, ActiveRequest(active))
    suspend fun addCategory(vendorId: String, name: String) = api.addCategory(vendorId, NameRequest(name))
    suspend fun addItem(vendorId: String, r: CreateItemRequest) = api.addItem(vendorId, r)
    suspend fun updateItem(itemId: String, r: UpdateItemRequest) = api.updateItem(itemId, r)
    suspend fun itemSubsidy(itemId: String) = api.itemSubsidy(itemId)
    suspend fun setItemSubsidy(itemId: String, r: ItemSubsidyRequest) = api.setItemSubsidy(itemId, r)
    suspend fun registerCompany(r: RegisterCompanyRequest) = api.registerCompany(r)
}

data class OrdersData(val orders: List<OrderDto>, val groups: List<GroupSummaryDto>)

class GroupRepository(private val api: ApiService, private val orders: OrderRepository) {
    suspend fun create(vendorId: String, title: String?,closesAt: String? = null) =
        api.createGroup(CreateGroupRequest(vendorId,title?.takeIf { it.isNotBlank() },closesAt?.takeIf { it.isNotBlank() }))
    suspend fun join(code: String) = api.joinGroup(JoinGroupRequest(code.trim()))
    suspend fun mine() = api.myGroups(0, 30)
    suspend fun get(id: String) = api.group(id)
    suspend fun invite(id: String, employeeId: String) = api.inviteToGroup(id, InviteRequest(employeeId))
    suspend fun directory() = api.directory()
    suspend fun messages(id: String, after: String?) = api.groupMessages(id, after)
    suspend fun sendMessage(id: String, text: String) = api.sendGroupMessage(id, SendMessageRequest(text))
    suspend fun nudge(id: String) = api.nudgeGroup(id)
    suspend fun confirm(id: String) = api.confirmGroup(id)
    suspend fun cancel(id: String) = api.cancelGroup(id)

    /**
     * The owner records that a member paid him his share. The order stays pending until every member is confirmed, and
     * only the owner can do it: the member's own word is not what settles it.
     */
    suspend fun markMemberPaid(groupId: String, employeeId: String, amount: String) =
        api.markGroupMemberPaid(groupId, employeeId, GroupMemberPaymentRequest(amount))
    /** Who owes whom in a shared order, and how the members settle it. */
    suspend fun settlement(id: String) = api.groupSettlement(id)
    suspend fun setPaymentMode(id: String, mode: String) = api.setGroupPaymentMode(id, GroupPaymentModeRequest(mode))
    suspend fun markPaid(id: String, employeeId: String) = api.markGroupMemberPaidNow(id, employeeId)
    suspend fun all(status: String?) = api.allGroups(status, 0, 50)
    suspend fun action(id: String, action: String) = api.groupAction(id, action)

    /** Replaces everything this person wants in the order; items not listed are removed (if the status allows it). */
    /** One entry per line: the same dish with different sizes/add-ons is a different line. The server prices the options. */
    suspend fun setMyLines(id: String, lines: List<GroupItemRequest>) = api.setMyItems(id, MyItemsRequest(lines.filter { it.quantity > 0 }))

    suspend fun setMyItems(id: String, quantities: Map<String, Int>) =
        api.setMyItems(id, MyItemsRequest(quantities.filterValues { it > 0 }.map { GroupItemRequest(it.key, it.value) }))

    /** One screen shows both: my own orders and the shared orders I take part in. */
    suspend fun ordersOverview(): OrdersData = coroutineScope {
        val single = async { orders.mine(0, 100) }
        val shared = async { mine() }
        OrdersData(single.await(), shared.await())
    }
}

class NotificationsRepository(private val api: ApiService) {
    suspend fun list(page: Int = 0) = api.notifications(page, 40)
    suspend fun unread(): Long = api.unreadCount().count
    suspend fun markRead(id: String) = api.markNotificationRead(id)
    suspend fun markAllRead() = api.markAllNotificationsRead()
    suspend fun preferences() = api.notificationPreferences()
    suspend fun updatePreference(value: NotificationPreferenceDto) = api.updateNotificationPreference(NotificationPreferenceRequest(value.category,value.pushEnabled,value.inAppEnabled))
}

class AssistantRepository(private val api: ApiService) {
    suspend fun chat(message: String) = api.assistantChat(AssistantChatRequest(message))
    suspend fun history() = api.assistantHistory()
    suspend fun clear() = api.clearAssistantHistory()

    /** Pressing the button on the draft card is the only thing that places the order. */
    suspend fun confirm(draftId: String) = api.confirmDraft(draftId)
}

/** Calls to the vendor about an order: by normal phone (the app dials) or inside the app (a call room the vendor joins). */
class CallRepository(private val api: ApiService) {
    suspend fun start(kind: String, targetId: String, channel: String): CallDto {
        val request = StartCallRequest(channel)
        return if (kind == "GROUP") api.startGroupCall(targetId, request) else api.startOrderCall(targetId, request)
    }
    suspend fun list(kind: String, targetId: String): List<CallDto> = if (kind == "GROUP") api.groupCalls(targetId) else api.orderCalls(targetId)
    suspend fun answer(id: String) = api.answerCall(id)
    suspend fun end(id: String) = api.endCall(id)

    /** The person says what the vendor said; the assistant works out whether it was confirmed, delayed, refused ... and the minutes. */
    suspend fun analyze(callId: String, note: String) = api.analyzeCall(callId, CallNoteRequest(note))
}

class InventoryRepository(private val api: ApiService) {
    suspend fun list(vendorId: String) = api.stock(vendorId)
    suspend fun create(vendorId: String, request: CreateStockRequest) = api.createStock(vendorId, request)
    suspend fun movements(stockId: String) = api.stockMovements(stockId)
    suspend fun adjust(stockId: String, delta: Double, reason: String, key: String) =
        api.adjustStock(stockId, StockAdjustmentRequest(delta, reason, key))
    suspend fun recipe(vendorId: String,menuItemId: String) = api.menuRecipe(vendorId,menuItemId)
    suspend fun saveRecipe(vendorId: String,menuItemId: String,components: List<RecipeLineRequest>) = api.replaceMenuRecipe(vendorId,menuItemId,RecipeRequest(components))
}


class RatingRepository(private val api: ApiService) {
    suspend fun rate(orderId: String, foodStars: Int, deliveryStars: Int?, comment: String?) =
        api.rateOrder(orderId, RateOrderRequest(foodStars, deliveryStars, comment?.takeIf { it.isNotBlank() }))
    suspend fun forOrder(orderId: String): OrderRatingDto? =
        try { api.orderRating(orderId) } catch (e: retrofit2.HttpException) { if (e.code() == 404) null else throw e }
    suspend fun forVendor(vendorId: String) = api.vendorRating(vendorId)
}

class BuffetRepository(private val api: ApiService) {
    suspend fun list() = api.buffets()
    suspend fun myReservations() = api.myBuffetReservations()
    suspend fun cancelReservation(sessionId: String,reservationId: String) = api.cancelBuffetReservation(sessionId,reservationId)

    /** The counter took the cash for this booking. */
    suspend fun collectCash(sessionId: String, reservationId: String) = api.collectBuffetCash(sessionId, reservationId)
    /** Who came, and how many: recorded on the order by the operator at the counter. */
    suspend fun attend(sessionId: String, reservationId: String, count: Int?) =
        api.attendBuffetReservation(sessionId, reservationId, BuffetAttendRequest(count))

    /** The reservations of one session, for whoever hands the meals over. */
    suspend fun reservations(sessionId: String) = api.buffetReservations(sessionId)

    /**
     * Confirms that a reserved meal was actually handed over. This is the moment that counts as consumption; it is
     * idempotent on the server so a second tap cannot record the same meal twice.
     */
    suspend fun deliver(sessionId: String, reservationId: String) = api.deliverBuffetReservation(sessionId, reservationId)

    /** Who collected, how many and when: the session's consumption log. */
    suspend fun consumption(sessionId: String) = api.buffetConsumption(sessionId)
    suspend fun create(request: CreateBuffetRequest) = api.createBuffet(request)
    suspend fun items(id: String) = api.buffetItems(id)
    suspend fun addItem(id: String, request: CreateBuffetItemRequest) = api.addBuffetItem(id, request)
    suspend fun quote(id: String, people: Int, lines: List<BuffetLineRequest>?) = api.quoteBuffet(id, BuffetQuoteRequest(people, lines))
    suspend fun reserve(id: String, people: Int, lines: List<BuffetLineRequest>? = null, paymentMode: String? = null) =
        api.reserveBuffet(id, BuffetReservationRequest(people, java.util.UUID.randomUUID().toString(), lines, paymentMode))
}
class ReportingRepository(private val api: ApiService) {
    suspend fun summary() = api.orderReportSummary()
    suspend fun byDepartment() = api.orderReportByDepartment()
    suspend fun byVendor() = api.orderReportByVendor()
    suspend fun unified(from: String?, to: String?) = api.unifiedReport(from?.takeIf { it.isNotBlank() }, to?.takeIf { it.isNotBlank() })
    suspend fun polls() = api.teamPolls()
    suspend fun createPoll(request: CreateTeamPollRequest) = api.createTeamPoll(request)
    suspend fun pollResults(id: String) = api.teamPollResults(id)

    suspend fun closePoll(id: String) = api.closeTeamPoll(id)

    /** The vote names the choice by its id: the server matches on the id, so a renamed choice still counts right. */
    suspend fun vote(id: String, optionId: String) = api.voteTeamPoll(id, VoteTeamPollRequest(optionId))
    suspend fun recurring() = api.recurringOrders()
    suspend fun createRecurring(request: CreateRecurringOrderRequest) = api.createRecurringOrder(request)
    suspend fun deactivateRecurring(id: String) = api.deactivateRecurringOrder(id)
}

class DeliveryRepository(private val api: ApiService) {
    suspend fun tracking(orderId: String) = api.deliveryTracking(orderId)

    /** Null while no driver has been assigned yet (the server answers 404): that is a normal state, not an error. */
    suspend fun trackingOrNull(orderId: String): DeliveryTrackingDto? =
        try { api.deliveryTracking(orderId) } catch (e: retrofit2.HttpException) { if (e.code() == 404) null else throw e }
    suspend fun destination() = api.deliveryDestination()
    suspend fun setDestination(latitude: Double, longitude: Double, label: String?) = api.setDeliveryDestination(DeliveryDestinationRequest(latitude, longitude, label?.ifBlank { null }))
    suspend fun assign(orderId: String,driverUserId: String) = api.assignDelivery(orderId,AssignDeliveryRequest(driverUserId))
    suspend fun myDeliveries() = api.driverDeliveries()
    suspend fun allDeliveries() = api.adminDeliveries()
    suspend fun availableDeliveries() = api.availableDeliveries()
    suspend fun claim(orderId: String) = api.claimDelivery(orderId)
    suspend fun updateLocation(id: String, latitude: Double, longitude: Double, accuracy: Double? = null) = api.updateDriverLocation(id,DriverLocationRequest(latitude,longitude,accuracy))
    suspend fun updateStatus(id: String,status: String) = api.updateDriverStatus(id,DriverStatusRequest(status))
}

class NutritionRepository(private val api: ApiService) {
    suspend fun preferences() = api.foodPreferences()
    suspend fun updatePreferences(request: FoodPreferencesRequest) = api.updateFoodPreferences(request)
    suspend fun recommendations(limit: Int = 10) = api.recommendations(limit)
    suspend fun daily(date: String? = null) = api.dailyNutrition(date)
    suspend fun menuDiet(vendorId: String) = api.menuDiet(vendorId)
    suspend fun nutrition(itemId: String) = api.nutrition(itemId)
    suspend fun updateNutrition(itemId: String, request: NutritionRequest) = api.updateNutrition(itemId,request)
    suspend fun verifyNutrition(itemId: String) = api.verifyNutrition(itemId)
}

/** Company events: the coordinator opens them, the owner approves and pays, the office receives, the company is billed. */
class CateringRepository(private val api: ApiService) {
    suspend fun events() = api.cateringEvents()
    suspend fun event(id: String) = api.cateringEvent(id)
    suspend fun create(title: String, date: String, headcount: Int, perPersonBudget: String) =
        api.createCateringEvent(CreateCateringEventRequest(title, date, headcount, perPersonBudget))
    suspend fun addOffer(id: String, vendorId: String, perPerson: String, menuSummary: String?) =
        api.addCateringOffer(id, CreateCateringOfferRequest(vendorId, perPerson, menuSummary))
    suspend fun selectOffer(id: String, offerId: String) = api.selectCateringOffer(id, offerId)
    suspend fun approve(id: String) = api.approveCateringEvent(id)
    suspend fun receive(id: String) = api.receiveCateringEvent(id)
}

class PaymentRepository(private val api: ApiService) {
    suspend fun create(provider: String,amount: Double,orderId: String) =
        api.createPayment(CreatePaymentRequest(provider,amount,"payment-$orderId-$provider",orderId))
    suspend fun balance(orderId: String) = api.paymentBalance(orderId)
    suspend fun cancelPending(orderId: String) = api.cancelPendingPayment(orderId)
    suspend fun pending() = api.pendingPayments()
    /** The office boy's own short list: cash he still has to collect, and cash he already has in his hand. */
    suspend fun cashQueue() = api.cashQueue()
    suspend fun cashCollected(id: String) = api.cashCollected(id)
    suspend fun confirm(id: String,reference: String) = api.confirmSettlement(id,ConfirmSettlementRequest(reference))
    /** Money back on an order that was called off, whole or part of it. */
    suspend fun refund(id: String, reason: String, reference: String, amount: Double? = null) =
        api.refundPayment(id, RefundPaymentRequest(reason, reference, amount))
    /** The payments on one order, newest first: what was charged and what came back. */
    suspend fun orderPayments(orderId: String) = api.orderPayments(orderId)

    // vendor settlements: the server computes every amount from delivered orders
    // One kind at a time: meals, office supplies, repairs, gifts or catering are five different settlements.
    suspend fun previewVendorSettlement(vendorId: String,from: String,to: String,commissionRate: String,kind: String? = null) =
        api.previewVendorSettlement(VendorSettlementPeriodRequest(vendorId,from,to,commissionRate,kind))
    suspend fun createVendorSettlement(vendorId: String,from: String,to: String,commissionRate: String,kind: String? = null) =
        api.createVendorSettlement(VendorSettlementPeriodRequest(vendorId,from,to,commissionRate,kind))
    suspend fun vendorSettlements() = api.vendorSettlements()
    suspend fun approveVendorSettlement(id: String) = api.approveVendorSettlement(id)
    suspend fun payVendorSettlement(id: String,reference: String) = api.payVendorSettlement(id,VendorSettlementPayRequest(reference))
    suspend fun voidVendorSettlement(id: String,reason: String) = api.voidVendorSettlement(id,VendorSettlementVoidRequest(reason))
}

class AuditRepository(private val api: ApiService) {
    suspend fun events(limit: Int = 200,action: String? = null,resourceType: String? = null,from: String? = null,to: String? = null) = api.auditEvents(limit,action,resourceType,from,to)
}

/** A report an administrator can take off the phone: the file the server makes, with the name a person expects to see. */
enum class ExportFormat(val fileName: String, val mime: String) {
    CONSUMPTION_XLSX("mealflow-consumption.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
    ORDERS_XLSX("mealflow-orders.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
    ORDERS_PDF("mealflow-orders.pdf", "application/pdf"),
    ORDERS_CSV("mealflow-orders.csv", "text/csv"),
    UNIFIED_XLSX("mealflow-unified.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
}

/**
 * Downloads a report with the person's own credentials and keeps it in the cache, so the share sheet has a real file
 * to hand to mail, Drive or WhatsApp. Nothing is written outside the app's cache.
 */
class ExportRepository(private val api: ApiService, private val context: android.content.Context) {

    suspend fun download(format: ExportFormat, from: String? = null, to: String? = null): java.io.File = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val body = when (format) {
            ExportFormat.CONSUMPTION_XLSX -> api.downloadConsumption()
            ExportFormat.ORDERS_XLSX -> api.downloadOrdersXlsx()
            ExportFormat.ORDERS_PDF -> api.downloadOrdersPdf()
            ExportFormat.ORDERS_CSV -> api.downloadOrdersCsv()
            // The unified table is asked for a period, so it carries the same dates the screen is showing.
            ExportFormat.UNIFIED_XLSX -> api.downloadUnifiedXlsx(from, to)
        }
        val directory = java.io.File(context.cacheDir, "exports").apply { mkdirs() }
        val file = java.io.File(directory, format.fileName)
        body.byteStream().use { input -> file.outputStream().use { output -> input.copyTo(output) } }
        file
    }
}
