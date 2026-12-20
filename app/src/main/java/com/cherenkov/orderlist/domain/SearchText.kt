package com.cherenkov.orderlist.domain

/**
 * Текст в том виде, в котором он сравнивается при поиске и в подсказках: без регистра
 * и без различия «ё»/«е» — на русской клавиатуре «ё» обычно набирают как «е»,
 * и иначе «петр» не нашло бы «Пётр».
 */
internal fun String.searchKey(): String = lowercase().replace('ё', 'е')
