package com.vinyasvastha.opdrecord;

import android.app.Activity;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.android.billingclient.api.AcknowledgePurchaseParams;
import com.android.billingclient.api.BillingClient;
import com.android.billingclient.api.BillingClientStateListener;
import com.android.billingclient.api.BillingFlowParams;
import com.android.billingclient.api.BillingResult;
import com.android.billingclient.api.PendingPurchasesParams;
import com.android.billingclient.api.ProductDetails;
import com.android.billingclient.api.Purchase;
import com.android.billingclient.api.QueryProductDetailsParams;
import com.android.billingclient.api.QueryProductDetailsResult;
import com.android.billingclient.api.QueryPurchasesParams;

import java.util.Collections;
import java.util.List;

final class Billing {

    private static final String TAG = "Billing";

    interface Owner {
        void onOwnership(boolean owned, @Nullable String priceText, boolean pending);
    }

    private final Activity host;
    private final TrialStore store;
    private final Owner owner;

    private BillingClient client;
    private volatile boolean ready;
    private volatile String priceText;
    private volatile boolean pending;

    Billing(Activity host, TrialStore store, Owner owner) {
        this.host = host;
        this.store = store;
        this.owner = owner;
    }

    void start() {
        try {
            client = BillingClient.newBuilder(host)
                    .enablePendingPurchases(
                            PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
                    .setListener((BillingResult r, @Nullable List<Purchase> ps) -> handleUpdate(r, ps))
                    .enableAutoServiceReconnection()
                    .build();

            client.startConnection(new BillingClientStateListener() {
                @Override public void onBillingSetupFinished(@NonNull BillingResult r) {
                    ready = (r.getResponseCode() == BillingClient.BillingResponseCode.OK);
                    if (!ready) {
                        Log.i(TAG, "billing unavailable: " + r.getResponseCode());
                        return;
                    }
                    queryProduct();
                    queryOwned();
                }

                @Override public void onBillingServiceDisconnected() {
                    ready = false;
                }
            });
        } catch (Exception e) {
            Log.e(TAG, "Billing setup error: " + e.getMessage());
        }
    }

    void onResume() {
        if (ready) { queryOwned(); }
    }

    @Nullable String priceText() { return priceText; }

    boolean pending() { return pending; }

    private void queryProduct() {
        if (client == null) return;
        QueryProductDetailsParams p = QueryProductDetailsParams.newBuilder()
                .setProductList(Collections.singletonList(QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(Unlock.PRODUCT_ID)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build()))
                .build();

        client.queryProductDetailsAsync(p,
                (BillingResult r, QueryProductDetailsResult result) -> {
            if (r.getResponseCode() != BillingClient.BillingResponseCode.OK) return;
            List<ProductDetails> list = result == null ? null : result.getProductDetailsList();
            if (list == null || list.isEmpty()) return;
            ProductDetails.OneTimePurchaseOfferDetails offer =
                    list.get(0).getOneTimePurchaseOfferDetails();
            priceText = offer == null ? null : offer.getFormattedPrice();
            owner.onOwnership(store.owned(), priceText, pending);
        });
    }

    private void queryOwned() {
        if (client == null) return;
        client.queryPurchasesAsync(
                QueryPurchasesParams.newBuilder()
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build(),
                (BillingResult r, List<Purchase> ps) -> {
                    if (r.getResponseCode() != BillingClient.BillingResponseCode.OK) return;
                    boolean owned = false;
                    boolean pend = false;
                    String orderId = null;
                    if (ps != null) {
                        for (Purchase p : ps) {
                            if (!p.getProducts().contains(Unlock.PRODUCT_ID)) continue;
                            if (p.getPurchaseState() == Purchase.PurchaseState.PURCHASED) {
                                owned = true;
                                orderId = p.getOrderId();
                                acknowledgeIfNeeded(p);
                                break;
                            }
                            if (p.getPurchaseState() == Purchase.PurchaseState.PENDING) {
                                pend = true;
                            }
                        }
                    }
                    this.pending = pend;
                    store.setOwned(owned, orderId);
                    owner.onOwnership(owned, priceText, pend);
                });
    }

    private void handleUpdate(BillingResult r, @Nullable List<Purchase> ps) {
        if (r.getResponseCode() != BillingClient.BillingResponseCode.OK || ps == null) return;
        for (Purchase p : ps) {
            if (!p.getProducts().contains(Unlock.PRODUCT_ID)) continue;
            if (p.getPurchaseState() == Purchase.PurchaseState.PURCHASED) {
                store.setOwned(true, p.getOrderId());
                acknowledgeIfNeeded(p);
                owner.onOwnership(true, priceText, false);
            } else if (p.getPurchaseState() == Purchase.PurchaseState.PENDING) {
                pending = true;
                owner.onOwnership(store.owned(), priceText, true);
            }
        }
    }

    private void acknowledgeIfNeeded(Purchase p) {
        if (p.isAcknowledged() || client == null) return;
        client.acknowledgePurchase(
                AcknowledgePurchaseParams.newBuilder()
                        .setPurchaseToken(p.getPurchaseToken())
                        .build(),
                (BillingResult r) -> {});
    }

    void launch() {
        if (!ready || client == null) return;
        QueryProductDetailsParams p = QueryProductDetailsParams.newBuilder()
                .setProductList(Collections.singletonList(QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(Unlock.PRODUCT_ID)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build()))
                .build();

        client.queryProductDetailsAsync(p,
                (BillingResult r, QueryProductDetailsResult result) -> {
            if (r.getResponseCode() != BillingClient.BillingResponseCode.OK) return;
            List<ProductDetails> list = result == null ? null : result.getProductDetailsList();
            if (list == null || list.isEmpty()) return;

            BillingFlowParams params = BillingFlowParams.newBuilder()
                    .setProductDetailsParamsList(Collections.singletonList(
                            BillingFlowParams.ProductDetailsParams.newBuilder()
                                    .setProductDetails(list.get(0))
                                    .build()))
                    .build();
            client.launchBillingFlow(host, params);
        });
    }
}
