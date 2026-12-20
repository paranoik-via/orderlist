# План выполнения задачи OrderList

Основание: `docs/REQUIREMENTS.md` (этап 1).
Этап 2 — последовательность работ. Каждый шаг завершается проверяемым результатом.

Статус конфигурации сборки: **проверена на осуществимость** (шаги 1-2 уже выполнены
в ходе этапа 2 как технический спайк, `gradlew :app:assembleDebug` = BUILD SUCCESSFUL).

---

## Блок A. Конфигурация сборки

### Шаг 1. Version catalog (`gradle/libs.versions.toml`)
Добавить версии и алиасы: `kotlin = 2.2.10`, `ksp = 2.2.10-2.0.2`, `composeBom = 2026.09.00`,
`room = 2.8.5`, `lifecycle = 2.11.0`, `activityCompose = 1.13.0`, `coreKtx = 1.19.1`,
`coroutines = 1.10.2`; плагины `kotlin-compose`, `ksp`.
**Результат:** каталог содержит всё необходимое, алиасы разрешаются.

### Шаг 2. `app/build.gradle.kts` и `gradle.properties`
- плагины: `com.android.application`, `org.jetbrains.kotlin.plugin.compose`, `com.google.devtools.ksp`;
- `compileSdk { version = release(37) { minorApiLevel = 1 } }` (TC-требование);
- `buildFeatures { compose = true }`;
- зависимости: Compose BOM + ui/material3/icons-extended/tooling, activity-compose,
  lifecycle (runtime-ktx, viewmodel-compose, runtime-compose), Room (runtime, ktx, compiler через `ksp`);
- тесты: junit, kotlinx-coroutines-test, compose ui-test-junit4, room-testing;
- в `gradle.properties` добавить `android.disallowKotlinSourceSets=false` (TC-1).
**Результат:** `gradlew :app:assembleDebug` собирается.
**Проверка:** выполнено, BUILD SUCCESSFUL.

---

## Блок B. Доменный слой и чистая логика (без Android-зависимостей)

### Шаг 3. Модель и форматирование дат
- `domain/Order.kt` — доменная модель `Order` (id, orderDate, customerName, customerPhone,
  productInfo, amount, note, createdAt).
- `domain/DateUtils.kt` — чистые функции: `startOfDayUtc(millis)`, `formatDate(millis): String`
  в `dd.MM.yyyy`, `formatDateTime(millis)`, `todayUtcMillis()`.
**Результат:** компилируется, не зависит от `android.*`.

### Шаг 4. Валидатор (FR-3)
- `domain/OrderValidator.kt`: класс с `validate(input: OrderInput): ValidationResult`,
  где `ValidationResult` содержит карту ошибок по полям (`nameError`, `phoneError`,
  `productError`, `amountError`, `noteError`, `dateError`) и флаг `isValid`.
- Ошибки возвращаются как enum-коды (`ValidationError`), а не как готовый текст,
  чтобы текст брался из `strings.xml` (NFR-1).
- `parseAmount(raw: String): Double?` — принимает точку и запятую.
**Результат:** класс без Android-зависимостей, готов к unit-тестам.

### Шаг 5. Генератор XLSX (FR-5.1 … FR-5.7, FR-5.15)
`excel/XlsxWriter.kt` — пакет чистого Kotlin, только `java.io`, `java.util`, `java.util.zip`:
- `XlsxWriter.write(out: OutputStream, sheetName: String, columns: List<Column>, rows: List<List<CellValue>>)`;
- `CellValue`: `Text(String)`, `Number(Double)`, `DateValue(epochMillis)`, `DateTimeValue(epochMillis)`, `Empty`;
- генерируемые части архива: `[Content_Types].xml`, `_rels/.rels`, `xl/workbook.xml`,
  `xl/_rels/workbook.xml.rels`, `xl/styles.xml`, `xl/worksheets/sheet1.xml`;
- стили: `0` — обычный, `1` — жирная шапка, `2` — дата `dd.mm.yyyy`, `3` — число `#,##0.00`,
  `4` — дата-время `dd.mm.yyyy hh:mm`, `5` — текст с `wrapText`;
- строки пишутся как `t="inlineStr"` (без `sharedStrings`), экранирование `& < > " '`
  и вырезание недопустимых для XML управляющих символов;
- даты -> серийный номер Excel: `days = floor(epochDay) + 25569` (система 1900 с учётом
  известного бага 29.02.1900), время — дробная часть суток;
- `freeze panes` на первой строке, ширины колонок из `Column.width`;
- имена листа экранируются и обрезаются до 31 символа (ограничение Excel).
**Результат:** класс, пригодный для JVM unit-тестов; отдельный `OrdersXlsxExporter`
собирает из `List<Order>` аргументы для `XlsxWriter`.

---

## Блок C. Слой данных

### Шаг 6. Room
- `data/OrderEntity.kt` — `@Entity(tableName = "orders")`;
- `data/OrderDao.kt` — `observeAll(): Flow<List<OrderEntity>>` с сортировкой
  `ORDER BY orderDate DESC, createdAt DESC`; `search(query: String): Flow<List<OrderEntity>>`;
  `getById(id): OrderEntity?`; `upsert`, `deleteById`, `insert`;
- `data/OrderDatabase.kt` — `@Database(entities=[OrderEntity::class], version=1, exportSchema=false)`
  (TC-4), singleton через `Room.databaseBuilder` с именем `orders.db`;
- `data/OrderMappers.kt` — `OrderEntity <-> Order`.
**Результат:** `kspDebugKotlin` генерирует реализацию DAO без ошибок.

### Шаг 7. Репозиторий
`data/OrderRepository.kt` — обёртка над DAO: `orders(query: String?): Flow<List<Order>>`,
`save(order): Long`, `delete(id)`, `byId(id)`. Все вызовы на `Dispatchers.IO`.
**Результат:** единственная точка доступа к данным для ViewModel.

---

## Блок D. Android-инфраструктура

### Шаг 8. Выбор контакта (FR-4)
`contacts/PickPhoneContactContract.kt`:
- `ActivityResultContract<Unit, Uri?>`, `createIntent` = `Intent(Intent.ACTION_PICK, Phone.CONTENT_URI)`;
- `contacts/ContactReader.kt` — `read(context, uri): PickedContact?`, читает `DISPLAY_NAME`
  и `NUMBER` из переданного URI (без разрешения `READ_CONTACTS`, FR-4.2);
- обработка отсутствия приложения контактов (`ActivityNotFoundException`, FR-4.4).
**Результат:** подстановка ФИО и телефона в форму; ручной ввод остаётся доступен.

### Шаг 9. Сохранение и шаринг файла (FR-5.10, FR-5.11)
- `export/ExportFileNames.kt` — `orders_yyyyMMdd_HHmmss.xlsx`;
- запись в `Uri` из `CreateDocument` через `contentResolver.openOutputStream`;
- `res/xml/file_paths.xml` + `FileProvider` в манифесте (authority
  `${applicationId}.fileprovider`, путь `cache-path` -> `export`);
- `export/ShareHelper.kt` — формирование `ACTION_SEND` с `FLAG_GRANT_READ_URI_PERMISSION`.
**Результат:** файл сохраняется в выбранную пользователем папку и отправляется в другие приложения.

---

## Блок E. UI

### Шаг 10. Тема и строки
- `ui/theme/Theme.kt`, `Color.kt`, `Type.kt` — Material 3, светлая/тёмная, dynamic color на API 31+;
- `res/values/themes.xml` -> `android:Theme.Material.Light.NoActionBar` (TC-5),
  `res/values-night/themes.xml` -> `android:Theme.Material.NoActionBar`;
- `res/values/strings.xml` — все русские строки интерфейса, включая тексты ошибок валидации.
**Результат:** нет хардкода строк в коде (NFR-1), тёмная тема работает.

### Шаг 11. ViewModel списка
`ui/list/OrderListViewModel.kt`:
- `StateFlow<OrderListUiState>` (список, строка поиска, флаг загрузки, флаг экспорта);
- `onQueryChange`, `delete(id)` + `undoDelete()` (FR-1.7);
- `buildXlsx(): ByteArray` — генерация в `Dispatchers.IO` (FR-5.12), отказ при пустом списке (FR-5.13);
- одноразовые события (`Channel`) для Snackbar-сообщений.

### Шаг 12. Экран списка
`ui/list/OrderListScreen.kt`: `Scaffold` + `TopAppBar` (поиск, «Сохранить в Excel», «Поделиться»),
`LazyColumn` с `OrderCard`, пустое состояние, FAB, `SnackbarHost`.

### Шаг 13. ViewModel формы
`ui/edit/OrderEditViewModel.kt`:
- загрузка заказа по `id` (0 = создание), состояние формы в `SavedStateHandle` (NFR-4);
- `onFieldChange`, `onContactPicked`, `onDateSelected`, `save()` с вызовом `OrderValidator`;
- `isDirty` для диалога подтверждения выхода (FR-2.10).

### Шаг 14. Экран формы
`ui/edit/OrderEditScreen.kt`: поле даты с `DatePickerDialog`, ФИО, телефон, кнопка
«Выбрать из контактов», многострочный «Товар», «Сумма», «Примечание», ошибки под полями,
кнопка «Сохранить», `AlertDialog` подтверждения выхода.

### Шаг 15. Навигация и Activity
- `MainActivity.kt` — `ComponentActivity` + `setContent { OrderListApp() }`;
- `ui/OrderListApp.kt` — навигация между списком и формой. Навигация реализуется
  на простом состоянии (`Screen` sealed class + `rememberSaveable`), без зависимости
  `navigation-compose`, чтобы не тянуть лишнюю библиотеку для двух экранов;
- удалить спайк (`SpikeActivity.kt`), прописать `MainActivity` в манифесте как LAUNCHER;
- манифест: без `INTERNET`, без `READ_CONTACTS` (NFR-5, FR-4.2).

---

## Блок F. Тестирование (этап 5)

### Шаг 16. Unit-тесты валидатора
`app/src/test/.../OrderValidatorTest.kt`: пустые/пробельные ФИО, товар; телефон с <5 цифр
и с недопустимыми символами; границы длин; сумма с запятой/точкой/мусором/отрицательная;
дата вне допустимого диапазона; успешный кейс.

### Шаг 17. Unit-тесты дат
`DateUtilsTest.kt`: `startOfDayUtc` идемпотентна; `formatDate` на известных метках;
Excel-серийники для 01.01.1970 (25569), 01.03.1900 (61), 09.10.2026.

### Шаг 18. Unit-тесты XLSX
`XlsxWriterTest.kt` / `OrdersXlsxExporterTest.kt`:
- результат открывается как `ZipFile`, содержит все обязательные части OOXML;
- `sheet1.xml` парсится `javax.xml.parsers.DocumentBuilder` (валидный XML);
- ячейка даты — числовая с нужным `s`; сумма — числовая; пустая сумма даёт пустую ячейку;
- кириллица читается обратно из XML без потерь;
- спецсимволы `& < > " '` экранированы, управляющие символы вырезаны (NFR-6);
- очень длинная строка (10 000 символов) не ломает генерацию;
- число строк = шапка + количество заказов.

### Шаг 19. Instrumented-тесты (по возможности)
`app/src/androidTest/...`: Room — вставка/чтение/поиск/удаление через in-memory БД;
Compose UI — заполнение формы и появление заказа в списке.
**Примечание:** требуют устройства/эмулятора. Если устройство недоступно, шаг
фиксируется как «не выполнен, требуется эмулятор», а функциональность подтверждается
unit-тестами и успешной сборкой.

### Шаг 20. Итоговая проверка
- `gradlew :app:test` — все unit-тесты зелёные;
- `gradlew :app:assembleDebug` — APK собран;
- `gradlew :app:lintDebug` — нет ошибок уровня error;
- сгенерированный `.xlsx` проверяется отдельным прогоном: файл создаётся из тестового
  набора заказов, распаковывается и его XML разбирается парсером;
- заполнить `docs/TEST_REPORT.md` результатами.

---

## Порядок выполнения и зависимости

```
A1 -> A2 ──> B3 -> B4 -> B5 ──┬─> F16, F17, F18
                              │
              C6 -> C7 ───────┤
                              │
              D8, D9 ─────────┤
                              │
       E10 -> E11 -> E12 ─────┤
       E10 -> E13 -> E14 -> E15 -> F19 -> F20
```

- Блоки B, C, D независимы друг от друга и могут выполняться в любом порядке.
- Блок E зависит от B, C, D.
- Тесты F16-F18 можно запускать сразу после блока B, не дожидаясь UI.

## Критерии готовности задачи
1. Все шаги 1-20 выполнены (кроме, возможно, шага 19 — при отсутствии эмулятора, с явной отметкой).
2. Выполнены критерии приёмки AC-1 … AC-5 из `docs/REQUIREMENTS.md`.
3. Спайк-код (`SpikeActivity.kt`) удалён из репозитория.
4. Результаты тестирования зафиксированы в `docs/TEST_REPORT.md`.

---

## Правки по итогам ревью (этап 3)

См. `docs/PLAN_REVIEW.md`. План изменён так:

- **Шаг 2:** убрана зависимость `material-icons-extended` (R-7).
- **Шаг 4:** `OrderValidator.validate(input, nowMillis)` — «сейчас» передаётся
  параметром (R-3); сумма округляется до 2 знаков (R-9).
- **Шаг 5:** `CellValue.DateValue` конвертируется через UTC, `CellValue.DateTimeValue` —
  через `ZoneId.systemDefault()` (R-2); строго соблюдается порядок элементов OOXML,
  `numFmtId >= 164`, `xml:space="preserve"`, два `fill` по умолчанию (R-10);
  имя листа санитизируется (R-11); используется `java.time` (R-12).
- **Шаг 6:** метод `search(...)` из DAO удалён — остаётся только `observeAll()` (R-1).
- **Шаг 7:** фильтрация по подстроке выполняется в Kotlin с `ignoreCase = true` (R-1);
  добавлен `restore(entity)` для отмены удаления с сохранением id (R-4).
- **Шаги 11, 13, 14, 15:** вместо двух ViewModel — один `OrdersViewModel` уровня Activity;
  состояние формы живёт в `rememberSaveable` на экране формы (R-6). На экране формы
  добавлен `BackHandler(enabled = isDirty)` (R-5). После экспорта Snackbar сообщает
  число выгруженных строк (R-8).
- **Шаг 9:** перед записью файла для шаринга каталог `cacheDir/export` очищается (R-13).
- **Блок F:** `gradlew :app:test` запускается сразу после блока B, до UI (R-15).
- **Шаг 19:** instrumented-тесты выполняются на существующем AVD
  `Pixel_3a_API_33_x86_64` (R-14).

---

## Статус выполнения (этапы 4-5, 2026-10-09)

Все шаги 1-20 выполнены. Результаты прогона — в `docs/TEST_REPORT.md`.

| Шаг | Статус |
|---|---|
| 1-2. Конфигурация сборки | выполнено |
| 3-5. Домен, даты, валидатор, генератор XLSX | выполнено |
| 6-7. Room, репозиторий | выполнено |
| 8-9. Контакты, сохранение/шаринг файла | выполнено |
| 10-15. Тема, строки, ViewModel, экраны, навигация | выполнено |
| 16-18. Unit-тесты (83) | выполнено, все зелёные |
| 19. Instrumented-тесты (15) | выполнено на эмуляторе Pixel_3a_API_33 |
| 20. Итоговая проверка | выполнено: сборка, тесты, lint, внешняя проверка `.xlsx` |

### Отклонения от плана, выявленные при реализации

- **Понадобилась зависимость `androidx.compose.material:material-icons-core`.**
  В плане не учтено: `material3` из Compose BOM 2026.09.00 **не** подтягивает
  `androidx.compose.material.icons` транзитивно, сборка падала с
  «Unresolved reference 'icons'». Версия берётся из BOM (1.7.8).
  Расширенный набор `material-icons-extended` не добавлялся (правка R-7 соблюдена).
- **Добавлен файл `ui/TestTags.kt`.** Для устойчивых Compose UI-тестов полям формы
  и кнопкам проставлены `testTag`: иначе тесты искали бы элементы по русским текстам,
  которые меняются вместе с переводом.
- **Исправлена ошибка lint `LocalContextGetResourceValueCall`.** Текст сообщения
  об успешном экспорте формируется через `LocalResources.current`, полученный
  в композиции, а не через `LocalContext.current` внутри колбэка.
- **Удалены неиспользуемые ресурсы шаблона** (`res/values/colors.xml`, строка
  `order_saved`) и избыточный `android:label` у activity — по замечаниям lint.
- **Добавлен `XlsxSampleFileTest`** — пишет образец файла в `app/build/xlsx-sample/`,
  чтобы критерий AC-3 можно было проверить сторонним читателем OOXML, а не только
  собственным парсером проекта.

---

## Этап 2. Справочник товаров (2026-12-20)

Основание: FR-6 в `docs/REQUIREMENTS.md`. Решения этапа 2: товар — это название
и необязательная цена; в заказе один товар (подставляется в поле «Товар»);
страница товаров открывается вкладками внизу экрана.

| Шаг | Содержание | Статус |
|---|---|---|
| 21. Точка отката | Проекта не было в git: `git init` и один базовый коммит состояния этапа 1 | выполнено |
| 22. Схема версии 1 | Включён экспорт схемы (`exportSchema = true`, аргумент `room.schemaLocation`), база ещё версии 1. Снята настоящая схема `app/schemas/.../1.json` | выполнено |
| 23. Данные и миграция | `ProductEntity`, `Product`, `ProductDao`, `ProductRepository`; база версии 2, `MIGRATION_1_2` | выполнено |
| 24. Логика без Android | `ProductValidator` (через `OrderValidator.validateAmount`), `ProductFilter` (поиск и сортировка) | выполнено |
| 25. Состояние | `productsUiState`, `saveProduct`, `deleteProduct`, `restoreProduct` в `OrdersViewModel` | выполнено |
| 26. Интерфейс | `AppNavigationBar`, `ProductsScreen` (режимы справочника и выбора), кнопка «Выбрать товар» в форме заказа | выполнено |
| 27. Тесты | 19 юнит-тестов, `MigrationTest`, `ProductDaoTest`, `ProductFlowUiTest` | выполнено, все зелёные |
| 28. Версия и документы | `versionCode = 2`, `versionName = "1.1"`, раздел FR-6 и TC-4…TC-7 в требованиях | выполнено |
| 29. Проверка этапа 2 | Сборка, юнит-тесты (102), инструментированные на эмуляторе (31), обновление поверх 1.0, lint, ручной осмотр | выполнено, результаты в `docs/TEST_REPORT.md` |

### Отклонения от плана

- **`assets.srcDir` устарел в AGP 9.3.** Каталог схем подключён через
  `assets.directories.add(...)` (TC-6 в требованиях).
- **Кроме `SearchField`, в общий код вынесено `EmptyState`.** Пустое состояние
  страницы товаров по вёрстке совпадает с пустым состоянием списка заказов.
- **При открытии экрана выбора снимается фокус с полей формы.** Экран выбора рисуется
  поверх формы, не заменяя её, поэтому поле ввода под ним сохраняло бы фокус —
  и клавиатура оставалась бы открытой поверх списка товаров.
- **Проверка обновления выполнена на настоящей установке.** На эмуляторе с 09.10.2026
  стояла версия 1.0 с базой версии 1; версия 1.1 установлена поверх неё.
- **`MigrationTest` обошёлся без `MigrationTestHelper`.** Хелпер из `androidx.room:room-testing`
  падает с `AbstractMethodError` из-за несовпадения версий `kotlinx-serialization` у приложения
  и у библиотеки тестов. База версии 1 создаётся в тесте прямо по `1.json` и открывается через
  `Room.databaseBuilder` с `MIGRATION_1_2`.
- **Очистка базы перед UI-тестами вынесена в `TestDatabaseCleaner`.** Она чистит и заказы,
  и товары; `OrderFlowUiTest` переведён на неё вместо собственной копии того же кода.
- **Сверх плана добавлены две UI-проверки:** системный «назад» со вкладки «Товары» возвращает
  к заказам; в режиме выбора товара нет удаления, но есть добавление.

### Не входит в этап 2

Наполнение справочника из текста прошлых заказов, несколько товаров в одном заказе,
контроль одинаковых названий, исправление отмены удаления заказов (известный дефект:
при двух удалениях подряд «Отменить» возвращает не тот заказ).

---

## Этап 3 — версия 2.0 «сбор заказов» (ветка v2-orders, 20.12.2026)

Назначение переформулировано заказчиком: собирать и хранить заказы от людей
(дата заказа, дата доставки, кто, что, цена; позиции бывают не из справочника;
дробное количество; дата доставки может быть неизвестна). План ревью —
`docs/PLAN_REVIEW.md` (этап 3), требования — `docs/REQUIREMENTS.md` 2.0.

| Шаг | Содержание | Статус |
|---|---|---|
| 30. Точка отката | Коммит 9b19f3d «Состояние 1.1» на ветке v2-orders | выполнено |
| 31. Данные | Новая база `orderlist.db` v1: `orders`, `order_items` (FK CASCADE), `products`; схема `1.json` снята; старый `orders.db` не открывается | выполнено |
| 32. Логика без Android | `OrderStatus` (переходы + вычисляемый AWAITING_DELIVERY), `OrderValidator` (новая форма), `OrderFilter`/`OrderSort`, `Customer.kt`, `statistics/Period.kt`, `statistics/StatisticsCalculator.kt`, `Quantities.kt` | выполнено |
| 33. Навигация | Вкладки «Заказы»/«Статистика» внизу + бургер-меню (`AppDrawer`): Заказы, Статистика, Товары, Экспорт | выполнено |
| 34. Заказы | Список с группами и поиском (`OrderListScreen`), форма с позициями (`OrderEditScreen`, `ProductPickerDialog`, `DateField`) | выполнено |
| 35. Товары | Убран режим выбора из старой формы, отдельный `ProductsViewModel` | выполнено |
| 36. Статистика | `StatisticsScreen` + `BarChart` (Compose): периоды, итоги, график, разбивки, «К доставке» | выполнено |
| 37. Экспорт | Отдельный раздел `ExportScreen`: период, Excel с составом заказа, «Сохранить»/«Поделиться» | выполнено |
| 38. Тесты | Инструментальные удалены (кроме `ProductDaoTest`), вместо них ручной план `docs/TEST_PLAN.md`. Юнит-тесты: 210 зелёных | выполнено |
| 39. Версия и документы | `versionCode = 3`, `versionName = "2.0"`; REQUIREMENTS переписан, TEST_REPORT дополнен | выполнено |

### Отклонения от плана и найденные при тестах дефекты

- **Период «Всё время» в экспорте давал 0 заказов** (дефект в `Period.contains`:
  `Period.All` не совпадал ни с чем) — исправлено, добавлены регрессионные тесты.
- **Поиск не находил «Пётр» по запросу «петр»** (ё/е) — введена нормализация
  `searchKey()` в поиске заказов, товаров и подсказках заказчиков.
- **Дефект отмены удаления заказов из этапа 1** (возвращался только последний
  удалённый) — устранён при переписывании списка.
- Инструментальные UI-тесты заменены ручным планом по решению заказчика
  («тесты пиши планом, их будет делать человек на телефоне»).
- Раздел статистики и экспорт сделаны как отдельные экраны с собственными
  ViewModel (StatisticsViewModel, ExportViewModel), «сегодня» в них обновляется
  при возврате в приложение (LifecycleResumeEffect).
