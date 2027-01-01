// 知华科技 · https://www.zhuatech.cn/ · 微信 zhuatech / zhuatech2
package cn.zhuatech.staffdesk;

import java.math.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

final class Money {
  static BigDecimal parse(String text, boolean rate) {
    if (text == null || !text.matches("[0-9]{1,10}(\\.[0-9]{1,2})?"))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请填写非负数字，整数最多十位，小数最多两位");
    var value = new BigDecimal(text).setScale(2);
    if (rate && value.compareTo(new BigDecimal("100")) > 0)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "提成比例不可超过 100%");
    return value;
  }

  static BigDecimal fee(BigDecimal amount, BigDecimal rate) {
    return amount.multiply(rate).movePointLeft(2).setScale(2, RoundingMode.HALF_UP);
  }

  // 累计应冲提成减去前次应冲部分。全退时与原单完全抵消。
  static BigDecimal adjustment(BigDecimal refunded, BigDecimal amount, BigDecimal rate) {
    return fee(refunded, rate).subtract(fee(refunded.add(amount), rate));
  }
}
