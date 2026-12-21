package mypack.sbeans;

import jakarta.ejb.Local;
import java.math.BigDecimal;
import java.util.List;
import mypack.dto.CartItemDTO;
import mypack.ebeans.Voucher;

@Local
public interface VoucherFacadeLocal {
    void create(Voucher voucher);
    void edit(Voucher voucher);
    void remove(Voucher voucher);
    Voucher find(Object id);
    List<Voucher> findAll();
    Voucher findByCode(String code);
    List<Integer> getRestrictedProductIds(Integer voucherId);
    void saveVoucherProducts(Integer voucherId, List<Integer> productIds);
    BigDecimal calculateVoucherDiscount(Voucher voucher, Integer userId, List<CartItemDTO> items);
    String validateVoucherError(Voucher voucher, Integer userId, List<CartItemDTO> items);
    BigDecimal getTotalDiscountGiven(Integer voucherId);
}
