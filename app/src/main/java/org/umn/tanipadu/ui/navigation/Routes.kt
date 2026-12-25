package org.umn.tanipadu.ui.navigation

import org.umn.tanipadu.data.Profile
import org.umn.tanipadu.data.Role
import org.umn.tanipadu.data.VerificationStatus

object Routes {
    const val ONBOARDING = "onboarding"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val ROLE = "role"
    const val PROFILE_SETUP = "profile/setup"
    const val PROFILE_EDIT = "profile/edit"
    const val PROFILE_CAMERA = "profile/camera"
    const val VERIFICATION = "verification"
    const val ACCOUNT = "account"
    const val KENDALA = "orders/{interestId}/kendala"
    const val KENDALA_CAMERA = "kendala/camera/{komoditasId}"
    const val PRICE_DETAIL = "prices/{komoditasId}"

    const val SELLER_HOME = "seller/home"
    const val SELLER_SALES = "seller/sales"
    const val SELLER_SELL = "seller/sell?offerId={offerId}&komoditasId={komoditasId}"
    const val SELLER_CAMERA = "seller/camera/{komoditasId}"
    const val SELLER_INCOMING = "seller/incoming?offerId={offerId}"
    const val SELLER_PRICES = "seller/prices"

    const val BUYER_HOME = "buyer/home"
    const val BUYER_MARKET = "buyer/market?seller={seller}&komoditas={komoditas}"
    const val BUYER_PRICES = "buyer/prices"
    const val BUYER_ORDERS = "buyer/orders"
    const val BUYER_OFFER = "buyer/offer/{offerId}"
    const val BUYER_AJUKAN = "buyer/ajukan/{offerId}"
    const val BUYER_SENT = "buyer/sent/{interestId}"

    const val MITRA_HOME = "mitra/home"
    const val MITRA_TASKS = "mitra/tasks"
    const val MITRA_ROUTE = "mitra/route"
    const val MITRA_DETAIL = "mitra/delivery/{deliveryId}"
    const val MITRA_CAMERA = "mitra/camera/{komoditasId}/{proofType}"
    const val MITRA_COMPLETE = "mitra/completed/{deliveryId}"

    const val ADMIN_HOME = "admin/home"
    const val ADMIN_PRICES = "admin/prices"
    const val ADMIN_ANALYTICS = "admin/analytics"
    const val ADMIN_USERS = "admin/users"
    const val ADMIN_KENDALA = "admin/kendala"
    const val ADMIN_ACTIVITY = "admin/activity"
    const val ADMIN_DELIVERIES = "admin/deliveries"

    private fun withQuery(base: String, vararg params: Pair<String, String?>): String =
        params.filter { it.second != null }.joinToString("&") { "${it.first}=${it.second}" }.let { if (it.isEmpty()) base else "$base?$it" }

    fun sell(offerId: String? = null, komoditasId: String? = null) = withQuery("seller/sell", "offerId" to offerId, "komoditasId" to komoditasId)
    fun kendala(interestId: String) = "orders/$interestId/kendala"
    fun kendalaCamera(komoditasId: String) = "kendala/camera/$komoditasId"
    fun priceDetail(komoditasId: String) = "prices/$komoditasId"
    fun camera(komoditasId: String) = "seller/camera/$komoditasId"
    fun incoming(offerId: String? = null) = "seller/incoming" + (offerId?.let { "?offerId=$it" } ?: "")
    fun market(seller: String? = null, komoditas: String? = null) = withQuery("buyer/market", "seller" to seller, "komoditas" to komoditas)
    fun offer(offerId: String) = "buyer/offer/$offerId"
    fun ajukan(offerId: String) = "buyer/ajukan/$offerId"
    fun sent(interestId: String) = "buyer/sent/$interestId"
    fun delivery(deliveryId: String) = "mitra/delivery/$deliveryId"
    fun mitraCamera(komoditasId: String, proofType: String) = "mitra/camera/$komoditasId/$proofType"
    fun deliveryCompleted(deliveryId: String) = "mitra/completed/$deliveryId"

    fun homeOf(role: Role?): String = when (role) {
        Role.PENJUAL -> SELLER_HOME
        Role.PEMBELI -> BUYER_HOME
        Role.LOGISTIK -> MITRA_HOME
        Role.ADMIN -> ADMIN_HOME
        null -> ROLE
    }

    fun afterLogin(user: Profile): String = when {
        user.peran == null -> ROLE
        user.peran == Role.ADMIN -> ADMIN_HOME
        user.verifikasi == VerificationStatus.BELUM_LENGKAP -> PROFILE_SETUP
        user.verifikasi == VerificationStatus.MENUNGGU || user.verifikasi == VerificationStatus.DITOLAK -> VERIFICATION
        else -> homeOf(user.peran)
    }
}
