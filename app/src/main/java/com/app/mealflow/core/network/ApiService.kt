package com.app.mealflow.core.network

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface ApiService {
    @GET("api/v1/catering/events") suspend fun cateringEvents(): List<CateringEventDto>
    @GET("api/v1/catering/events/{id}") suspend fun cateringEvent(@Path("id") id: String): CateringEventDto
    @POST("api/v1/catering/events") suspend fun createCateringEvent(@Body request: CreateCateringEventRequest): CateringEventDto
    @POST("api/v1/catering/events/{id}/offers") suspend fun addCateringOffer(@Path("id") id: String, @Body request: CreateCateringOfferRequest): CateringEventDto
    @POST("api/v1/catering/events/{id}/offers/{offerId}/select") suspend fun selectCateringOffer(@Path("id") id: String, @Path("offerId") offerId: String): CateringEventDto
    @POST("api/v1/catering/events/{id}/approve") suspend fun approveCateringEvent(@Path("id") id: String): CateringEventDto
    @POST("api/v1/catering/events/{id}/receive") suspend fun receiveCateringEvent(@Path("id") id: String): CateringEventDto
    @POST("api/v1/orders/{id}/vendor-cancel") suspend fun vendorCancelOrder(@Path("id") id: String, @Body request: VendorCancelRequest): OrderDto
    @GET("api/v1/me/orders/statement") suspend fun ordersStatement(@Query("from") from: String?, @Query("to") to: String?): OrderStatementDto
    /** The signed-in employee changes his own order. The server's path is /mine: /lines never existed and answered 404. */
    @PUT("api/v1/orders/{id}/mine") suspend fun updateOrderLines(@Path("id") id: String, @Body request: UpdateOrderLinesRequest): OrderDto
    @POST("api/v1/payments") suspend fun createPayment(@Body request: CreatePaymentRequest): PaymentIntentDto
    @GET("api/v1/payments/orders/{orderId}/balance") suspend fun paymentBalance(@Path("orderId") orderId: String): PaymentBalanceDto
    @POST("api/v1/payments/orders/{orderId}/cancel-pending") suspend fun cancelPendingPayment(@Path("orderId") orderId: String)
    @GET("api/v1/i18n/messages") suspend fun i18nMessages(@Query("lang") lang: String): I18nCatalogueDto
    @GET("api/v1/admin/audit") suspend fun auditEvents(@Query("limit") limit: Int = 200,@Query("action") action: String? = null,@Query("resourceType") resourceType: String? = null,@Query("from") from: String? = null,@Query("to") to: String? = null): List<AuditEventDto>
    @GET("api/v1/payments/pending") suspend fun pendingPayments(): List<PendingPaymentDto>
    @GET("api/v1/payments/cash-queue") suspend fun cashQueue(): List<CashToCollectDto>
    @POST("api/v1/payments/{id}/cash-collected") suspend fun cashCollected(@Path("id") id: String): PaymentIntentDto
    @POST("api/v1/payments/{id}/confirm-settlement") suspend fun confirmSettlement(@Path("id") id: String,@Body request: ConfirmSettlementRequest): PaymentIntentDto
    @POST("api/v1/payments/{id}/refund") suspend fun refundPayment(@Path("id") id: String,@Body request: RefundPaymentRequest): PaymentIntentDto

    @GET("api/v1/me/food-preferences") suspend fun foodPreferences(): FoodPreferencesDto
    @PUT("api/v1/me/food-preferences") suspend fun updateFoodPreferences(@Body request: FoodPreferencesRequest)
    @GET("api/v1/me/nutrition/daily") suspend fun dailyNutrition(@Query("date") date: String? = null): DailyNutritionDto
    @GET("api/v1/me/recommendations") suspend fun recommendations(@Query("limit") limit: Int = 10): List<RecommendationDto>
    @GET("api/v1/vendors/{id}/menu/nutrition") suspend fun menuDiet(@Path("id") id: String): List<MenuItemDietDto>
    @GET("api/v1/menu-items/{id}/nutrition") suspend fun nutrition(@Path("id") id: String): NutritionDto
    @PUT("api/v1/menu-items/{id}/nutrition") suspend fun updateNutrition(@Path("id") id: String, @Body request: NutritionRequest): NutritionDto
    @POST("api/v1/menu-items/{id}/nutrition/verify") suspend fun verifyNutrition(@Path("id") id: String)

    @POST("api/v1/auth/login") suspend fun login(@Body request: LoginRequest): LoginResponse
    @POST("api/v1/auth/refresh") suspend fun refresh(@Body request: RefreshRequest): RefreshResponse
    @POST("api/v1/auth/logout") suspend fun logout(@Body request: LogoutRequest)
    @POST("api/v1/auth/forgot-password") suspend fun forgotPassword(@Body request: ForgotPasswordRequest): GenericMessageDto
    @POST("api/v1/auth/reset-password") suspend fun resetPassword(@Body request: ResetPasswordRequest): GenericMessageDto

    @GET("api/v1/employees/me") suspend fun me(): EmployeeDto
    @GET("api/v1/me/wallet") suspend fun wallet(): WalletDto
    @GET("api/v1/me/ledger") suspend fun ledger(@Query("page") page: Int, @Query("size") size: Int): List<LedgerEntryDto>

    /** Uploads a picture and returns its path; the server keeps the bytes and serves them back. */
    @POST("api/v1/images") suspend fun uploadImage(@Body body: okhttp3.RequestBody): UploadedImageDto

    @GET("api/v1/vendors") suspend fun vendors(): List<VendorDto>
    @GET("api/v1/vendors/{id}/menu") suspend fun menu(@Path("id") id: String): MenuDto
    @GET("api/v1/menu-items/{id}/options") suspend fun itemOptions(@Path("id") id: String): List<OptionGroupDto>
    @POST("api/v1/menu-items/{id}/option-groups") suspend fun createOptionGroup(@Path("id") id: String, @Body request: CreateOptionGroupRequest): OptionGroupDto
    @POST("api/v1/option-groups/{id}/options") suspend fun createOption(@Path("id") id: String, @Body request: CreateOptionRequest): OptionDto
    @DELETE("api/v1/option-groups/{id}") suspend fun deleteOptionGroup(@Path("id") id: String)
    @POST("api/v1/settlements/vendors/preview") suspend fun previewVendorSettlement(@Body request: VendorSettlementPeriodRequest): VendorSettlementPreviewDto
    @POST("api/v1/settlements/vendors") suspend fun createVendorSettlement(@Body request: VendorSettlementPeriodRequest): VendorSettlementDto
    @GET("api/v1/settlements/vendors") suspend fun vendorSettlements(): List<VendorSettlementDto>
    @POST("api/v1/settlements/vendors/{id}/approve") suspend fun approveVendorSettlement(@Path("id") id: String): VendorSettlementDto
    @POST("api/v1/settlements/vendors/{id}/pay") suspend fun payVendorSettlement(@Path("id") id: String, @Body request: VendorSettlementPayRequest): VendorSettlementDto
    @POST("api/v1/settlements/vendors/{id}/void") suspend fun voidVendorSettlement(@Path("id") id: String, @Body request: VendorSettlementVoidRequest): VendorSettlementDto

    // Office stock bought from a registered supplier: the coordinator records it, or the supplier says what he delivered.
    @POST("api/v1/supplies/purchases") suspend fun recordSuppliesPurchase(@Body request: SuppliesPurchaseRequest): SuppliesPurchaseDto
    @GET("api/v1/supplies/purchases") suspend fun suppliesPurchases(@Query("vendorId") vendorId: String? = null): List<SuppliesPurchaseDto>
    @POST("api/v1/supplies/purchases/mine") suspend fun recordMySuppliesPurchase(@Body request: SuppliesPurchaseRequest): SuppliesPurchaseDto
    @GET("api/v1/supplies/purchases/mine") suspend fun mySuppliesPurchases(): List<SuppliesPurchaseDto>
    /** What happened to the money on one order, a refund and its reference included. */
    @GET("api/v1/payments/orders/{orderId}/payments") suspend fun orderPayments(@Path("orderId") orderId: String): List<PaymentIntentDto>

    @POST("api/v1/orders/quote") suspend fun quote(@Body request: PlaceOrderRequest): OrderQuoteDto
    @POST("api/v1/orders") suspend fun placeOrder(@Body request: PlaceOrderRequest, @Header("Idempotency-Key") key: String): OrderDto
    @GET("api/v1/orders/mine") suspend fun myOrders(@Query("page") page: Int, @Query("size") size: Int): List<OrderDto>
    @GET("api/v1/orders/{id}") suspend fun order(@Path("id") id: String): OrderDto
    @POST("api/v1/orders/{id}/cancel-mine") suspend fun cancelMine(@Path("id") id: String): OrderDto
    @POST("api/v1/orders/{id}/cancel-request/{decision}") suspend fun decideCancelRequest(@Path("id") id: String, @Path("decision") decision: String): OrderDto

    @GET("api/v1/orders") suspend fun allOrders(@Query("status") status: String?, @Query("page") page: Int, @Query("size") size: Int): List<OrderDto>
    @POST("api/v1/orders/{id}/{action}") suspend fun orderAction(@Path("id") id: String, @Path("action") action: String,
                                                                 @Body body: OrderActionRequest? = null): OrderDto

    @GET("api/v1/employees") suspend fun employees(): List<EmployeeDto>
    @GET("api/v1/employees/drivers") suspend fun drivers(): List<EmployeeDto>
    @POST("api/v1/employees") suspend fun addEmployee(@Body request: AddEmployeeRequest): EmployeeDto
    @retrofit2.http.PATCH("api/v1/employees/{id}") suspend fun setEmployeeActive(@Path("id") id: String, @Body request: EmployeeActiveRequest): EmployeeDto
    @GET("api/v1/departments") suspend fun departments(): List<DepartmentDto>
    @POST("api/v1/departments") suspend fun addDepartment(@Body request: NameRequest): DepartmentDto

    @GET("api/v1/subsidy-policies") suspend fun policies(): List<PolicyDto>
    @POST("api/v1/subsidy-policies") suspend fun createPolicy(@Body request: CreatePolicyRequest): PolicyDto
    @DELETE("api/v1/subsidy-policies/{id}") suspend fun deactivatePolicy(@Path("id") id: String)
    @PUT("api/v1/allowances/company") suspend fun setCompanyAllowance(@Body request: AllowanceRequest)

    @GET("api/v1/allowance-settings") suspend fun allowanceSettings(): AllowanceSettingsDto
    @PUT("api/v1/allowance-settings") suspend fun setAllowanceSettings(@Body request: AllowanceSettingsDto): AllowanceSettingsDto

    @GET("api/v1/inventory/vendors/{vendorId}/stock") suspend fun stock(@Path("vendorId") vendorId: String): List<StockDto>
    @GET("api/v1/inventory/stock/{stockId}/movements") suspend fun stockMovements(@Path("stockId") stockId: String): List<StockMovementDto>
    @POST("api/v1/inventory/vendors/{vendorId}/stock") suspend fun createStock(@Path("vendorId") vendorId: String, @Body request: CreateStockRequest): StockDto
    @POST("api/v1/inventory/stock/{stockId}/adjustments") suspend fun adjustStock(@Path("stockId") stockId: String, @Body request: StockAdjustmentRequest): StockMovementDto
    @GET("api/v1/inventory/vendors/{vendorId}/menu-items/{menuItemId}/recipe") suspend fun menuRecipe(@Path("vendorId") vendorId: String,@Path("menuItemId") menuItemId: String): List<RecipeComponentDto>
    @PUT("api/v1/inventory/vendors/{vendorId}/menu-items/{menuItemId}/recipe") suspend fun replaceMenuRecipe(@Path("vendorId") vendorId: String,@Path("menuItemId") menuItemId: String,@Body request: RecipeRequest): List<RecipeComponentDto>

    @GET("api/v1/vendors/{id}/managers") suspend fun vendorManagers(@Path("id") id: String): List<VendorManagerDto>
    @POST("api/v1/vendors/{id}/managers") suspend fun addVendorManager(@Path("id") id: String, @Body body: VendorManagerRequest)
    @DELETE("api/v1/vendors/{id}/managers/{employeeId}") suspend fun removeVendorManager(@Path("id") id: String, @Path("employeeId") employeeId: String)

    @POST("api/v1/vendors") suspend fun createVendor(@Body request: CreateVendorRequest): VendorDto
    @PATCH("api/v1/vendors/{id}/active") suspend fun setVendorActive(@Path("id") id: String, @Body request: ActiveRequest)
    @POST("api/v1/vendors/{id}/categories") suspend fun addCategory(@Path("id") id: String, @Body request: NameRequest): CategoryDto
    @POST("api/v1/vendors/{id}/items") suspend fun addItem(@Path("id") id: String, @Body request: CreateItemRequest): MenuItemDto
    @GET("api/v1/menu-items/{id}/subsidy") suspend fun itemSubsidy(@Path("id") id: String): ItemSubsidyDto
    @PUT("api/v1/menu-items/{id}/subsidy") suspend fun setItemSubsidy(@Path("id") id: String, @Body request: ItemSubsidyRequest): ItemSubsidyDto

    @PATCH("api/v1/menu-items/{id}") suspend fun updateItem(@Path("id") id: String, @Body request: UpdateItemRequest): MenuItemDto

    @GET("api/v1/employees/directory") suspend fun directory(): List<DirectoryEntryDto>
    @GET("api/v1/employees/{id}/wallet") suspend fun employeeWallet(@Path("id") id: String): WalletDto
    @GET("api/v1/orders") suspend fun employeeOrders(@Query("employeeId") employeeId: String): List<OrderDto>
    @POST("api/v1/group-orders") suspend fun createGroup(@Body request: CreateGroupRequest): GroupOrderDto
    @POST("api/v1/group-orders/join") suspend fun joinGroup(@Body request: JoinGroupRequest): GroupOrderDto
    @GET("api/v1/group-orders/mine") suspend fun myGroups(@Query("page") page: Int, @Query("size") size: Int): List<GroupSummaryDto>
    @GET("api/v1/group-orders/{id}") suspend fun group(@Path("id") id: String): GroupOrderDto
    @POST("api/v1/group-orders/{id}/invite") suspend fun inviteToGroup(@Path("id") id: String, @Body request: InviteRequest): GroupOrderDto
    @PUT("api/v1/group-orders/{id}/my-items") suspend fun setMyItems(@Path("id") id: String, @Body request: MyItemsRequest): GroupOrderDto
    @POST("api/v1/group-orders/{id}/members/{employeeId}/payment") suspend fun markGroupMemberPaid(@Path("id") id: String, @Path("employeeId") employeeId: String, @Body request: GroupMemberPaymentRequest): GroupOrderDto
    @GET("api/v1/group-orders/{id}/settlement") suspend fun groupSettlement(@Path("id") id: String): GroupSettlementDto
    /** The owner records that a member handed him the cash. Anyone else gets ONLY_ORGANIZER. */
    @POST("api/v1/group-orders/{id}/members/{employeeId}/paid") suspend fun markGroupMemberPaidNow(@Path("id") id: String, @Path("employeeId") employeeId: String): GroupOrderDto
    @PUT("api/v1/group-orders/{id}/payment-mode") suspend fun setGroupPaymentMode(@Path("id") id: String, @Body request: GroupPaymentModeRequest): GroupOrderDto
    @POST("api/v1/group-orders/{id}/confirm") suspend fun confirmGroup(@Path("id") id: String): GroupOrderDto
    @POST("api/v1/group-orders/{id}/cancel-mine") suspend fun cancelGroup(@Path("id") id: String): GroupOrderDto
    @GET("api/v1/group-orders") suspend fun allGroups(@Query("status") status: String?, @Query("page") page: Int, @Query("size") size: Int): List<GroupOrderDto>
    @POST("api/v1/group-orders/{id}/{action}") suspend fun groupAction(@Path("id") id: String, @Path("action") action: String): GroupOrderDto

    @GET("api/v1/me/notification-preferences") suspend fun notificationPreferences(): List<NotificationPreferenceDto>
    @PUT("api/v1/me/notification-preferences") suspend fun updateNotificationPreference(@Body request: NotificationPreferenceRequest)
    @GET("api/v1/notifications") suspend fun notifications(@Query("page") page: Int, @Query("size") size: Int): List<NotificationDto>
    @GET("api/v1/notifications/unread-count") suspend fun unreadCount(): UnreadDto
    @POST("api/v1/notifications/{id}/read") suspend fun markNotificationRead(@Path("id") id: String)
    @POST("api/v1/notifications/read-all") suspend fun markAllNotificationsRead()
    @PUT("api/v1/me/device") suspend fun registerDevice(@Body request: DeviceRequest)

    @GET("api/v1/group-orders/{id}/messages") suspend fun groupMessages(@Path("id") id: String, @Query("after") after: String?): List<ChatMessageDto>
    @POST("api/v1/group-orders/{id}/messages") suspend fun sendGroupMessage(@Path("id") id: String, @Body request: SendMessageRequest): ChatMessageDto
    @POST("api/v1/group-orders/{id}/nudge") suspend fun nudgeGroup(@Path("id") id: String)

    @POST("api/v1/ai/chat") suspend fun assistantChat(@Body request: AssistantChatRequest): AssistantReplyDto
    @GET("api/v1/ai/history") suspend fun assistantHistory(): List<AssistantMessageDto>
    @DELETE("api/v1/ai/history") suspend fun clearAssistantHistory()
    @POST("api/v1/ai/drafts/{id}/confirm") suspend fun confirmDraft(@Path("id") id: String): ConfirmedDto

    @POST("api/v1/group-orders/from-order/{orderId}") suspend fun shareOrder(@Path("orderId") orderId: String): GroupOrderDto
    @PATCH("api/v1/vendors/{id}/phone") suspend fun setVendorPhone(@Path("id") id: String, @Body request: PhoneRequest)
    @PATCH("api/v1/vendors/{id}/prep-minutes") suspend fun setVendorPrepMinutes(@Path("id") id: String, @Body request: PrepMinutesRequest)

    @POST("api/v1/orders/{id}/calls") suspend fun startOrderCall(@Path("id") id: String, @Body request: StartCallRequest): CallDto
    @POST("api/v1/group-orders/{id}/calls") suspend fun startGroupCall(@Path("id") id: String, @Body request: StartCallRequest): CallDto
    @GET("api/v1/orders/{id}/calls") suspend fun orderCalls(@Path("id") id: String): List<CallDto>
    @GET("api/v1/group-orders/{id}/calls") suspend fun groupCalls(@Path("id") id: String): List<CallDto>
    @POST("api/v1/calls/{id}/answer") suspend fun answerCall(@Path("id") id: String): CallDto
    @POST("api/v1/calls/{id}/end") suspend fun endCall(@Path("id") id: String): CallDto
    @POST("api/v1/ai/calls/{id}/analyze") suspend fun analyzeCall(@Path("id") id: String, @Body request: CallNoteRequest): CallAnalysisDto

    @POST("api/v1/companies") suspend fun registerCompany(@Body request: RegisterCompanyRequest): CompanyDto

    @POST("api/v1/orders/{id}/rating") suspend fun rateOrder(@Path("id") id: String, @Body request: RateOrderRequest): OrderRatingDto
    @GET("api/v1/orders/{id}/rating") suspend fun orderRating(@Path("id") id: String): OrderRatingDto
    @GET("api/v1/vendors/{id}/rating") suspend fun vendorRating(@Path("id") id: String): VendorRatingDto

    @GET("api/v1/buffets") suspend fun buffets(): List<BuffetSessionDto>
    @GET("api/v1/buffets/me/buffet-reservations") suspend fun myBuffetReservations(): List<MyBuffetReservationDto>
    @GET("api/v1/buffets/{sessionId}/reservations") suspend fun buffetReservations(@Path("sessionId") sessionId: String): List<BuffetReservationDto>
    @POST("api/v1/buffets/{sessionId}/reservations/{reservationId}/deliver") suspend fun deliverBuffetReservation(
        @Path("sessionId") sessionId: String, @Path("reservationId") reservationId: String): BuffetReservationDto
    /** Who came: the operator records the number of people who turned up. The screens do not offer it yet. */
    @POST("api/v1/buffets/{sessionId}/reservations/{reservationId}/attend") suspend fun attendBuffetReservation(
        @Path("sessionId") sessionId: String, @Path("reservationId") reservationId: String, @Body request: BuffetAttendRequest
    ): BuffetReservationDto
    /** The cash for a booking, taken at the counter; it is what closes a cash week for the buffet. */
    @POST("api/v1/buffets/{sessionId}/reservations/{reservationId}/collect-cash") suspend fun collectBuffetCash(
        @Path("sessionId") sessionId: String, @Path("reservationId") reservationId: String): BuffetReservationDto
    @GET("api/v1/buffets/{sessionId}/consumption") suspend fun buffetConsumption(@Path("sessionId") sessionId: String): List<BuffetConsumptionDto>
    @POST("api/v1/buffets/{sessionId}/reservations/{reservationId}/cancel") suspend fun cancelBuffetReservation(
        @Path("sessionId") sessionId: String,@Path("reservationId") reservationId: String
    )
    @POST("api/v1/buffets") suspend fun createBuffet(@Body request: CreateBuffetRequest): BuffetSessionDto
    @GET("api/v1/buffets/{id}/items") suspend fun buffetItems(@Path("id") id: String): List<BuffetItemDto>
    @POST("api/v1/buffets/{id}/items") suspend fun addBuffetItem(@Path("id") id: String, @Body request: CreateBuffetItemRequest): BuffetItemDto
    @POST("api/v1/buffets/{id}/quote") suspend fun quoteBuffet(@Path("id") id: String, @Body request: BuffetQuoteRequest): BuffetPriceDto
    @POST("api/v1/buffets/{id}/reserve") suspend fun reserveBuffet(@Path("id") id: String, @Body request: BuffetReservationRequest): BuffetReservationDto
    @POST("api/v1/orders/{orderId}/delivery/assign") suspend fun assignDelivery(@Path("orderId") orderId: String, @Body request: AssignDeliveryRequest): DeliveryTrackingDto
    @GET("api/v1/orders/{orderId}/tracking") suspend fun deliveryTracking(@Path("orderId") orderId: String): DeliveryTrackingDto
    @GET("api/v1/company/delivery-destination") suspend fun deliveryDestination(): DeliveryDestinationDto
    @PUT("api/v1/company/delivery-destination") suspend fun setDeliveryDestination(@Body request: DeliveryDestinationRequest): DeliveryDestinationDto
    /** Every delivery in the company: the administrator's and the coordinator's view, not the driver's own list. */
    @GET("api/v1/deliveries") suspend fun adminDeliveries(): List<AdminDeliveryDto>
    /** The shared pool: orders ready for pickup that no driver has taken yet. */
    @GET("api/v1/driver/deliveries/available") suspend fun availableDeliveries(): List<AvailableDeliveryDto>
    /** Taking one out of the pool. The server decides who gets it if two drivers press at once. */
    @POST("api/v1/driver/deliveries/{orderId}/claim") suspend fun claimDelivery(@Path("orderId") orderId: String): DriverDeliveryDto
    @GET("api/v1/driver/deliveries") suspend fun driverDeliveries(): List<DriverDeliveryDto>
    @POST("api/v1/driver/deliveries/{id}/location") suspend fun updateDriverLocation(@Path("id") id: String, @Body request: DriverLocationRequest)
    @POST("api/v1/driver/deliveries/{id}/status") suspend fun updateDriverStatus(@Path("id") id: String, @Body request: DriverStatusRequest)
    // The report files themselves, streamed so a phone never holds the whole sheet in memory.
    @retrofit2.http.Streaming @GET("api/v1/reports/consumption.xlsx") suspend fun downloadConsumption(): okhttp3.ResponseBody
    @retrofit2.http.Streaming @GET("api/v1/reports/orders.xlsx") suspend fun downloadOrdersXlsx(): okhttp3.ResponseBody
    @retrofit2.http.Streaming @GET("api/v1/reports/orders.pdf") suspend fun downloadOrdersPdf(): okhttp3.ResponseBody
    @retrofit2.http.Streaming @GET("api/v1/reports/orders.csv") suspend fun downloadOrdersCsv(): okhttp3.ResponseBody

    @GET("api/v1/reports/orders/summary") suspend fun orderReportSummary(): OrderReportSummaryDto
    @GET("api/v1/reports/orders/by-department") suspend fun orderReportByDepartment(): List<ReportDimensionDto>
    /** Every service in one table: per employee, what he spent and what he still owes. */
    @retrofit2.http.Streaming @GET("api/v1/reports/unified.xlsx") suspend fun downloadUnifiedXlsx(@Query("from") from: String? = null, @Query("to") to: String? = null): okhttp3.ResponseBody
    @GET("api/v1/reports/unified") suspend fun unifiedReport(@Query("from") from: String? = null, @Query("to") to: String? = null): UnifiedReportDto
    @GET("api/v1/reports/orders/by-vendor") suspend fun orderReportByVendor(): List<ReportDimensionDto>
    @GET("api/v1/team-polls") suspend fun teamPolls(): List<TeamPollDto>
    @POST("api/v1/team-polls") suspend fun createTeamPoll(@Body request: CreateTeamPollRequest): TeamPollDto
    @POST("api/v1/team-polls/{id}/vote") suspend fun voteTeamPoll(@Path("id") id: String, @Body request: VoteTeamPollRequest)
    @GET("api/v1/team-polls/{id}/results") suspend fun teamPollResults(@Path("id") id: String): TeamPollDto
    /** Closing is the administrator's or the coordinator's decision, and it is final: a second close is a no-op. */
    @POST("api/v1/team-polls/{id}/close") suspend fun closeTeamPoll(@Path("id") id: String)
    @GET("api/v1/recurring-orders") suspend fun recurringOrders(): List<RecurringOrderDto>
    @POST("api/v1/recurring-orders") suspend fun createRecurringOrder(@Body request: CreateRecurringOrderRequest): RecurringOrderDto
    @POST("api/v1/recurring-orders/{id}/deactivate") suspend fun deactivateRecurringOrder(@Path("id") id: String)


    // ---- Office Services
    // ---- gifts and occasions
    @GET("api/v1/gifts/campaigns") suspend fun giftCampaigns(@Query("status") status: String? = null): List<GiftCampaignDto>
    @GET("api/v1/gifts/campaigns/{id}") suspend fun giftCampaign(@Path("id") id: String): GiftCampaignDto
    @POST("api/v1/gifts/campaigns") suspend fun createGiftCampaign(@Body request: GiftCreateRequest): GiftCampaignDto
    @POST("api/v1/gifts/campaigns/{id}/cancel") suspend fun cancelGiftCampaign(@Path("id") id: String, @Body request: GiftReasonRequest): GiftCampaignDto
    @GET("api/v1/gifts/suppliers") suspend fun giftSuppliers(): List<GiftSupplierDto>
    @POST("api/v1/gifts/campaigns/{id}/quotes") suspend fun quoteGiftCampaign(@Path("id") id: String, @Body request: GiftQuoteRequest): GiftCampaignDto
    @POST("api/v1/gifts/campaigns/{id}/quotes/{quoteId}/select") suspend fun selectGiftQuote(@Path("id") id: String, @Path("quoteId") quoteId: String): GiftCampaignDto
    @POST("api/v1/gifts/campaigns/{id}/quotes/{quoteId}/approve") suspend fun approveGiftQuote(@Path("id") id: String, @Path("quoteId") quoteId: String): GiftCampaignDto
    @POST("api/v1/gifts/campaigns/{id}/quotes/{quoteId}/decline") suspend fun declineGiftQuote(@Path("id") id: String, @Path("quoteId") quoteId: String, @Body request: GiftReasonRequest): GiftCampaignDto
    @POST("api/v1/gifts/campaigns/{id}/receive") suspend fun receiveGiftCampaign(@Path("id") id: String): GiftCampaignDto
    @POST("api/v1/gifts/campaigns/{id}/handouts") suspend fun recordGiftHandout(@Path("id") id: String, @Body request: GiftHandoutRequest): GiftCampaignDto
    @POST("api/v1/gifts/campaigns/{id}/handouts/{employeeId}/undo") suspend fun undoGiftHandout(@Path("id") id: String, @Path("employeeId") employeeId: String): GiftCampaignDto
    @GET("api/v1/gifts/campaigns/{id}/recipients") suspend fun giftRecipients(@Path("id") id: String): List<GiftRecipientDto>
    @GET("api/v1/gifts/mine") suspend fun myGifts(): List<GiftMineDto>

    @GET("api/v1/office/settings") suspend fun officeSettings(): OfficeSettingsDto
    @PUT("api/v1/office/admin/settings") suspend fun saveOfficeSettings(@Body request: OfficeSettingsRequest): OfficeSettingsDto
    @GET("api/v1/office/locations") suspend fun officeLocations(): List<OfficeLocationDto>
    @POST("api/v1/office/admin/locations") suspend fun createOfficeLocation(@Body request: OfficeLocationRequest): OfficeLocationDto
    @GET("api/v1/office/categories") suspend fun officeCategories(): List<OfficeCategoryDto>
    @POST("api/v1/office/admin/categories") suspend fun createOfficeCategory(@Body request: OfficeCategoryRequest): OfficeCategoryDto
    @GET("api/v1/office/products") suspend fun officeProducts(@Query("categoryId") categoryId: String? = null, @Query("q") q: String? = null): List<OfficeProductDto>
    @GET("api/v1/office/manage/inventory") suspend fun officeInventory(): List<OfficeManagedProductDto>
    @POST("api/v1/office/manage/products") suspend fun createOfficeProduct(@Body request: OfficeProductRequest): OfficeManagedProductDto
    @PATCH("api/v1/office/manage/products/{id}") suspend fun patchOfficeProduct(@Path("id") id: String, @Body request: OfficeProductPatch): OfficeManagedProductDto
    @POST("api/v1/office/manage/products/{id}/stock") suspend fun changeOfficeStock(@Path("id") id: String, @Body request: OfficeStockRequest): OfficeManagedProductDto
    @POST("api/v1/office/orders") suspend fun placeOfficeOrder(@Body request: OfficePlaceOrderRequest): OfficeOrderDto
    @GET("api/v1/office/orders") suspend fun myOfficeOrders(): List<OfficeOrderDto>
    @GET("api/v1/office/orders/{id}") suspend fun officeOrder(@Path("id") id: String): OfficeOrderDto
    @POST("api/v1/office/orders/{id}/cancel") suspend fun cancelOfficeOrder(@Path("id") id: String, @Body request: OfficeReasonRequest): OfficeOrderDto
    @POST("api/v1/office/orders/{id}/receive") suspend fun receiveOfficeOrder(@Path("id") id: String): OfficeOrderDto
    @POST("api/v1/office/requests") suspend fun createOfficeRequest(@Body request: OfficeCreateRequest): OfficeRequestDto
    @GET("api/v1/office/requests") suspend fun myOfficeRequests(): List<OfficeRequestDto>
    @GET("api/v1/office/requests/{id}") suspend fun officeRequest(@Path("id") id: String): OfficeRequestDto
    @POST("api/v1/office/requests/{id}/approve-price") suspend fun approveOfficePrice(@Path("id") id: String, @Body request: OfficeApproveRequest): OfficeRequestDto
    @POST("api/v1/office/requests/{id}/decline-price") suspend fun declineOfficePrice(@Path("id") id: String, @Body request: OfficeReasonRequest): OfficeRequestDto
    @POST("api/v1/office/requests/{id}/cancel") suspend fun cancelOfficeRequest(@Path("id") id: String, @Body request: OfficeReasonRequest): OfficeRequestDto
    @POST("api/v1/office/requests/{id}/receive") suspend fun receiveOfficeRequest(@Path("id") id: String): OfficeRequestDto
    @GET("api/v1/office/account") suspend fun officeAccount(): OfficeAccountDto
    @GET("api/v1/office/account/transactions") suspend fun officeTransactions(): List<OfficeEntryDto>
    @GET("api/v1/office/account/statements") suspend fun officeStatement(@Query("period") period: String): OfficeStatementDto
    @GET("api/v1/office/provider/orders") suspend fun providerOfficeOrders(@Query("status") status: String? = null): List<OfficeOrderDto>
    @POST("api/v1/office/provider/orders/{id}/deliver") suspend fun providerDeliverOrder(@Path("id") id: String, @Body request: OfficeHandoverRequest): OfficeOrderDto
    @GET("api/v1/office/credit/me") suspend fun myOfficeCredit(): OfficeMyCreditDto
    @GET("api/v1/office/provider/credit") suspend fun providerOfficeCredit(): List<OfficeCreditDto>
    @POST("api/v1/office/provider/credit/{id}/paid") suspend fun markOfficeCreditPaid(@Path("id") id: String): OfficeCreditDto
    @POST("api/v1/office/credit/{id}/refund") suspend fun refundOfficeCredit(@Path("id") id: String, @Body request: OfficeRefundCreditRequest): OfficeCreditDto
    @GET("api/v1/office/provider/reimbursements") suspend fun officeReimbursements(): List<OfficeReimbursementDto>
    @POST("api/v1/office/admin/import/products/preview") suspend fun previewProductsImport(@Body request: OfficeImportFileRequest): OfficeImportProductPreview
    @POST("api/v1/office/admin/import/products/commit") suspend fun commitProductsImport(@Body request: OfficeImportFileRequest): OfficeImportResult
    @POST("api/v1/office/admin/import/employees/preview") suspend fun previewEmployeesImport(@Body request: OfficeImportFileRequest): OfficeImportEmployeePreview
    @POST("api/v1/office/admin/import/employees/commit") suspend fun commitEmployeesImport(@Body request: OfficeImportFileRequest): OfficeImportResult
    @GET("api/v1/maintenance/requests") suspend fun maintenanceRequests(@Query("status") status: String? = null): List<MaintenanceRequestDto>
    @POST("api/v1/maintenance/requests") suspend fun createMaintenance(@Body request: MaintenanceCreateRequest): MaintenanceRequestDto
    @POST("api/v1/maintenance/requests/{id}/assign") suspend fun maintenanceAssign(@Path("id") id: String, @Body request: MaintenanceAssignRequest): MaintenanceRequestDto
    @POST("api/v1/maintenance/requests/{id}/decline") suspend fun maintenanceDecline(@Path("id") id: String, @Body request: MaintenanceReasonRequest): MaintenanceRequestDto
    /** The company turns the request down, with the reason on record. Only while the work has not started. */
    @POST("api/v1/maintenance/requests/{id}/reject") suspend fun maintenanceReject(@Path("id") id: String, @Body request: MaintenanceReasonRequest): MaintenanceRequestDto
    @POST("api/v1/maintenance/requests/{id}/quote") suspend fun maintenanceQuote(@Path("id") id: String, @Body request: MaintenanceQuoteRequest): MaintenanceRequestDto
    @POST("api/v1/maintenance/requests/{id}/offers/{offerId}/select") suspend fun maintenanceSelectOffer(@Path("id") id: String, @Path("offerId") offerId: String): MaintenanceRequestDto
    @POST("api/v1/maintenance/requests/{id}/approve-price") suspend fun maintenanceApprovePrice(@Path("id") id: String): MaintenanceRequestDto
    @POST("api/v1/maintenance/requests/{id}/complete") suspend fun maintenanceComplete(@Path("id") id: String, @Body request: MaintenanceCompleteRequest): MaintenanceRequestDto
    @POST("api/v1/maintenance/requests/{id}/confirm") suspend fun maintenanceConfirm(@Path("id") id: String): MaintenanceRequestDto
    @POST("api/v1/maintenance/requests/{id}/paid") suspend fun maintenancePaid(@Path("id") id: String): MaintenanceRequestDto
    @GET("api/v1/office/admin/reports") suspend fun officeReport(@Query("from") from: String? = null, @Query("to") to: String? = null): OfficeReportDto
    @GET("api/v1/office/admin/platform-fees") suspend fun officePlatformFees(@Query("from") from: String? = null, @Query("to") to: String? = null): OfficeFeeReportDto
    @POST("api/v1/office/admin/reimbursements/{id}/settled") suspend fun settleOfficeReimbursement(@Path("id") id: String): OfficeReimbursementDto
    @POST("api/v1/office/provider/requests/{id}/close") suspend fun closeOfficeRequest(@Path("id") id: String, @Body request: OfficeReasonRequest): OfficeRequestDto
    @POST("api/v1/office/provider/requests/{id}/free") suspend fun markOfficeRequestFree(@Path("id") id: String): OfficeRequestDto
    @POST("api/v1/office/provider/orders/{id}/{action}") suspend fun providerOrderAction(@Path("id") id: String, @Path("action") action: String, @Body request: OfficeReasonRequest): OfficeOrderDto
    @GET("api/v1/office/provider/requests") suspend fun providerOfficeRequests(@Query("status") status: String? = null): List<OfficeRequestDto>
    /** The item went back after delivery: the office boy (or an administrator) says so, with the reason. */
    @POST("api/v1/office/provider/requests/{id}/return") suspend fun returnOfficeRequest(@Path("id") id: String, @Body request: OfficeReasonRequest): OfficeRequestDto
    @GET("api/v1/office/provider/credit/refunded") suspend fun refundedOfficeCredit(): OfficeRefundedToEmployeesDto
    /** His whole position in one row of numbers: cash, the week, the salary tab, in his hand, given back. */
    @GET("api/v1/office/provider/suppliers") suspend fun supplierAccounts(): List<SupplierAccountDto>
    @GET("api/v1/office/provider/suppliers/{id}/entries") suspend fun supplierEntries(@Path("id") id: String): List<SupplierEntryDto>
    @POST("api/v1/office/provider/suppliers/purchases") suspend fun addSupplierPurchase(@Body request: SupplierPurchaseRequest): SupplierEntryDto
    @POST("api/v1/office/provider/suppliers/payments") suspend fun addSupplierPayment(@Body request: SupplierPaymentRequest): SupplierEntryDto
    @PUT("api/v1/office/provider/suppliers/terms") suspend fun setSupplierTerms(@Body request: SupplierTermsRequest): SupplierAccountDto
    @GET("api/v1/office/provider/summary") suspend fun providerOfficeSummary(): OfficeProviderSummaryDto
    @POST("api/v1/office/provider/requests/{id}/quotation") suspend fun providerQuote(@Path("id") id: String, @Body request: OfficeQuotationRequest): OfficeRequestDto
    @POST("api/v1/office/provider/requests/{id}/unavailable") suspend fun providerUnavailable(@Path("id") id: String, @Body request: OfficeUnavailableRequest): OfficeRequestDto
    @POST("api/v1/office/provider/requests/{id}/reject") suspend fun providerRejectRequest(@Path("id") id: String, @Body request: OfficeReasonRequest): OfficeRequestDto
    @POST("api/v1/office/provider/requests/{id}/ready") suspend fun providerReady(@Path("id") id: String, @Body request: OfficeReadyRequest): OfficeRequestDto
    @POST("api/v1/office/provider/requests/{id}/{action}") suspend fun providerRequestAction(@Path("id") id: String, @Path("action") action: String, @Body body: OfficePurchaseRequest? = null): OfficeRequestDto
    @GET("api/v1/office/provider/accounts") suspend fun providerOfficeAccounts(): List<OfficeAccountRowDto>
    @GET("api/v1/office/admin/settlements") suspend fun officeSettlements(@Query("period") period: String): OfficeSettlementDto
    @GET("api/v1/office/accounts/{employeeId}") suspend fun officeEmployeeAccount(@Path("employeeId") employeeId: String): OfficeAccountDto
    @GET("api/v1/office/accounts/{employeeId}/statements") suspend fun officeEmployeeStatement(@Path("employeeId") employeeId: String, @Query("period") period: String): OfficeStatementDto
    @POST("api/v1/office/accounts/{employeeId}/payments") suspend fun collectOfficePayment(@Path("employeeId") employeeId: String, @Body request: OfficePaymentRequest): OfficePaymentResultDto
    @GET("api/v1/office/provider/performance") suspend fun officePerformance(): OfficePerformanceDto
    @GET("api/v1/office/provider/my-sales") suspend fun officeMySales(): OfficeMySalesDto
    @GET("api/v1/office/admin/providers") suspend fun officeProviders(): List<OfficeProviderDto>
    @PUT("api/v1/office/admin/providers/{employeeId}") suspend fun setOfficeProvider(@Path("employeeId") employeeId: String, @Body request: OfficeProviderRequest): OfficeProviderDto
    // ---- coffee and water contracts (the company pays; the employee orders nothing)
    @GET("api/v1/office/admin/subscriptions") suspend fun officeSubscriptions(@Query("status") status: String? = null): List<OfficeSubscriptionDto>
    @POST("api/v1/office/admin/subscriptions") suspend fun createOfficeSubscription(@Body request: OfficeSubscriptionRequest): OfficeSubscriptionDto
    @PATCH("api/v1/office/admin/subscriptions/{id}") suspend fun patchOfficeSubscription(@Path("id") id: String, @Body request: OfficeSubscriptionPatch): OfficeSubscriptionDto
    @POST("api/v1/office/admin/subscriptions/{id}/raise") suspend fun raiseOfficeSubscription(@Path("id") id: String): OfficeSubscriptionDeliveryDto
    /** Ending a contract on purpose: it stops today and cancels the deliveries it has not received. */
    @POST("api/v1/office/admin/subscriptions/{id}/cancel") suspend fun cancelOfficeSubscription(@Path("id") id: String, @Body request: OfficeReasonRequest): OfficeSubscriptionDto
    @GET("api/v1/office/admin/subscriptions/deliveries") suspend fun officeSubscriptionDeliveries(@Query("status") status: String? = null): List<OfficeSubscriptionDeliveryDto>
    @GET("api/v1/office/admin/subscriptions/invoices") suspend fun officeSubscriptionInvoices(@Query("status") status: String? = null): List<OfficeSubscriptionInvoiceDto>
    @POST("api/v1/office/admin/subscriptions/invoices/{id}/pay") suspend fun payOfficeSubscriptionInvoice(@Path("id") id: String, @Body request: OfficeSubscriptionPayRequest): OfficeSubscriptionInvoiceDto
    @GET("api/v1/office/admin/company-account") suspend fun officeCompanyAccount(): OfficeCompanyAccountDto
    @GET("api/v1/office/provider/subscriptions/deliveries") suspend fun providerSubscriptionDeliveries(@Query("status") status: String? = null): List<OfficeSubscriptionDeliveryDto>
    @POST("api/v1/office/provider/subscriptions/deliveries/{id}/confirm") suspend fun confirmSubscriptionDelivery(@Path("id") id: String, @Body request: OfficeSubscriptionConfirmRequest): OfficeSubscriptionDeliveryDto
    @POST("api/v1/office/provider/subscriptions/deliveries/{id}/skip") suspend fun skipSubscriptionDelivery(@Path("id") id: String, @Body request: OfficeReasonRequest): OfficeSubscriptionDeliveryDto
}
