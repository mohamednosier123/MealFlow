package com.app.mealflow

import android.content.Context
import com.app.mealflow.core.data.AdminRepository
import com.app.mealflow.core.data.AuthRepository
import com.app.mealflow.core.data.CartRepository
import com.app.mealflow.core.data.CatalogRepository
import com.app.mealflow.core.data.OrderRepository
import com.app.mealflow.core.data.PaymentRepository
import com.app.mealflow.core.data.WalletRepository
import com.app.mealflow.core.network.SessionStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Hilt entry point. The existing AppContainer stays the single place that wires the network stack, and Hilt owns its lifetime.
 * New screens and view models can ask for a repository directly (@Inject) instead of receiving the whole container; the
 * repositories below are the same instances the container holds, so nothing is created twice.
 */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides @Singleton fun appContainer(@ApplicationContext context: Context): AppContainer = AppContainer(context)
    @Provides fun sessionStore(c: AppContainer): SessionStore = c.sessionStore
    @Provides fun authRepository(c: AppContainer): AuthRepository = c.auth
    @Provides fun catalogRepository(c: AppContainer): CatalogRepository = c.catalog
    @Provides fun orderRepository(c: AppContainer): OrderRepository = c.orders
    @Provides fun cartRepository(c: AppContainer): CartRepository = c.cart
    @Provides fun walletRepository(c: AppContainer): WalletRepository = c.wallet
    @Provides fun adminRepository(c: AppContainer): AdminRepository = c.admin
    @Provides fun paymentRepository(c: AppContainer): PaymentRepository = c.payments
}
