#!/usr/bin/env python3
"""生成微信/支付宝样式的付款截图，用于 OCR 端到端测试"""
from PIL import Image, ImageDraw, ImageFont

FONT = "/System/Library/Fonts/Hiragino Sans GB.ttc"
W, H = 1080, 1920
GREY = (117, 117, 117)
BLACK = (0, 0, 0)


def font(size):
    return ImageFont.truetype(FONT, size)


def wechat(path):
    img = Image.new("RGB", (W, H), (255, 255, 255))
    d = ImageDraw.Draw(img)
    # 顶部状态栏时间（真实截图都有）
    d.text((60, 50), "14:30", font=font(40), fill=BLACK)
    # 支付成功（大标题）
    d.text((W // 2, 400), "支付成功", font=font(64), fill=BLACK, anchor="mm")
    # 大字金额：¥ 小号 + 数字大号（微信真实布局）
    d.text((W // 2 - 160, 560), "¥", font=font(48), fill=BLACK, anchor="mm")
    d.text((W // 2 + 20, 570), "25.00", font=font(88), fill=BLACK, anchor="mm")
    # 付款对象
    d.text((W // 2, 720), "付款给 · 星巴克咖啡", font=font(48), fill=GREY, anchor="mm")
    # 详情字段（左右两列，微信样式）
    rows = [
        ("当前状态", "已支付"),
        ("付款时间", "2026-09-08 14:30:25"),
        ("付款方式", "零钱"),
        ("商户全称", "深圳全家便利店"),
        ("交易单号", "4200002388202609081234567"),
    ]
    y = 900
    for label, value in rows:
        d.text((100, y), label, font=font(40), fill=GREY)
        d.text((W - 100, y), value, font=font(40), fill=BLACK, anchor="ra")
        y += 120
    img.save(path)


def alipay(path):
    img = Image.new("RGB", (W, H), (255, 255, 255))
    d = ImageDraw.Draw(img)
    d.text((60, 50), "14:30", font=font(40), fill=BLACK)
    d.text((100, 380), "账单详情", font=font(56), fill=BLACK)
    # 支付宝大字金额：负号 + 数字（无 ¥）
    d.text((W // 2, 560), "-25.00", font=font(96), fill=BLACK, anchor="mm")
    rows = [
        ("付款时间", "2026-09-08 14:30"),
        ("付款方式", "余额宝"),
        ("商品说明", "全家便利店消费"),
        ("商家订单号", "2026090822001423456789"),
        ("收款方", ""),
    ]
    y = 760
    for label, value in rows:
        d.text((100, y), label, font=font(40), fill=GREY)
        if value:
            d.text((W - 100, y), value, font=font(40), fill=BLACK, anchor="ra")
        else:
            # 支付宝真实样式：收款方标签下一行显示名字
            d.text((W - 100, y + 90), "华润万家超市（科兴店）", font=font(40), fill=BLACK, anchor="ra")
        y += 170
    img.save(path)


wechat("/tmp/wechat_pay.png")
alipay("/tmp/alipay_pay.png")
print("generated")
