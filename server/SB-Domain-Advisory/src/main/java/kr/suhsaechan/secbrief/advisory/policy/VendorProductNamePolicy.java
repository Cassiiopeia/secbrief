package kr.suhsaechan.secbrief.advisory.policy;

import java.util.Locale;

/**
 * 제조사·제품 이름 합치기 (순수 함수): "Cisco" + "IOS XE" > "Cisco IOS XE", 제품명이 제조사로 시작하면 제조사를 다시 붙이지 않음
 * 예: "Acronis" + "Acronis Backup" > "Acronis Backup"
 */
public final class VendorProductNamePolicy {

    private VendorProductNamePolicy() {
    }

    public static String join(String vendorName, String productName) {
        String vendor = vendorName == null ? "" : vendorName.strip();
        String product = productName == null ? "" : productName.strip();
        if (vendor.isEmpty() || startsWithWholeWord(product, vendor)) {
            return product;
        }
        return (vendor + " " + product).strip();
    }

    // 제조사 이름이 제품명의 첫 단어(들)와 같은지 (대소문자 무시, 단어 경계)
    private static boolean startsWithWholeWord(String product, String vendor) {
        String lowerProduct = product.toLowerCase(Locale.ROOT);
        String lowerVendor = vendor.toLowerCase(Locale.ROOT);
        return lowerProduct.equals(lowerVendor)
                || (lowerProduct.startsWith(lowerVendor) && Character.isWhitespace(lowerProduct.charAt(lowerVendor.length())));
    }
}
