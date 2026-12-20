package com.cherenkov.orderlist.ui

/**
 * Метки для автоматических UI-тестов, если они появятся. Вынесены в константы, чтобы
 * тесты не искали элементы по текстам, которые меняются вместе с переводом.
 */
object TestTags {

    // Навигация
    const val MENU_BUTTON = "menu_button"
    const val TAB_ORDERS = "tab_orders"
    const val TAB_STATISTICS = "tab_statistics"
    const val SECTION_ORDERS = "section_orders"
    const val SECTION_STATISTICS = "section_statistics"
    const val SECTION_PRODUCTS = "section_products"
    const val SECTION_EXPORT = "section_export"

    // Список заказов
    const val ORDER_LIST = "order_list"
    const val ADD_ORDER = "add_order"
    const val GROUP_ACTIVE = "group_active"
    const val GROUP_DELIVERED = "group_delivered"
    const val GROUP_CANCELLED = "group_cancelled"
    const val GROUP_ALL = "group_all"

    // Форма заказа
    const val FIELD_DATE = "field_date"
    const val FIELD_DELIVERY_DATE = "field_delivery_date"
    const val CLEAR_DELIVERY_DATE = "clear_delivery_date"
    const val FIELD_NAME = "field_name"
    const val FIELD_CONTACT = "field_contact"
    const val PICK_CONTACT = "pick_contact"
    const val ADD_CATALOG_LINE = "add_catalog_line"
    const val ADD_CUSTOM_LINE = "add_custom_line"
    const val LINE_NAME = "line_name_"
    const val LINE_QUANTITY = "line_quantity_"
    const val LINE_PRICE = "line_price_"
    const val FIELD_NOTE = "field_note"
    const val SAVE_ORDER = "save_order"
    const val STATUS_ASSEMBLE = "status_assemble"
    const val STATUS_DELIVER = "status_deliver"
    const val STATUS_CANCEL = "status_cancel"

    // Справочник товаров
    const val ADD_PRODUCT = "add_product"
    const val PRODUCT_LIST = "product_list"
    const val PRODUCT_NAME = "product_name"
    const val PRODUCT_PRICE = "product_price"
    const val SAVE_PRODUCT = "save_product"
}
