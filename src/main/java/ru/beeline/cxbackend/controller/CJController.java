/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import ru.beeline.cxbackend.annotation.ApiErrorCodes;
import ru.beeline.cxbackend.annotation.ApiStandardErrors;
import ru.beeline.cxbackend.annotation.CustomHeaders;
import ru.beeline.cxbackend.domain.cj.CJ;
import ru.beeline.cxbackend.dto.*;
import ru.beeline.cxbackend.dto.alerts.CjAlertsDto;
import ru.beeline.cxbackend.dto.e2e.CjE2eDto;
import ru.beeline.cxbackend.dto.owners.ErrorMessageDto;
import ru.beeline.cxbackend.exception.ConflictException;
import ru.beeline.cxbackend.exception.NotFoundException;
import ru.beeline.cxbackend.service.CJService;
import ru.beeline.cxbackend.service.CJimportFromBpmnService;
import ru.beeline.cxbackend.service.CjAlertsService;
import ru.beeline.cxbackend.service.CjBpmnCreateService;
import ru.beeline.cxbackend.service.CjE2eService;

import java.util.List;
import java.util.Objects;

import static ru.beeline.cxbackend.utils.Constant.USER_ID_HEADER;

@RestController
@RequestMapping
@Tag(
        name = "CJ",
        description = "Customer Journey (CJ): список/получение/создание/изменение/удаление CJ, импорт/обновление из BPMN, алерты."
)
@Slf4j
public class CJController {

    @Autowired
    private CJService cjService;

    @Autowired
    private CJimportFromBpmnService cJimportFromBpmnService;

    @Autowired
    private CjBpmnCreateService cjBpmnCreateService;

    @Autowired
    private CjAlertsService cjAlertsService;

    @Autowired
    private CjE2eService cjE2eService;

    @GetMapping("/api/v1/cx/bpmn/cj/validate/{doc-id}")
    @ApiStandardErrors
    @Operation(
            summary = "Валидация BPMN документа",
            description = "Загружает BPMN из document-service по id файла и проверяет его по правилам парсинга CJ.")
    @ApiErrorCodes({400, 500})
    @ApiResponse(responseCode = "200", description = "BPMN валиден")
    public ResponseEntity<Void> validateBpmn(@PathVariable("doc-id") Integer docId,
                                             @RequestHeader(value = USER_ID_HEADER, required = false) Long userId) {
        cJimportFromBpmnService.validateByDocId(docId.longValue(), userId);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/api/cx/v1/cj/alerts")
    @ApiStandardErrors
    @Operation(
            summary = "CJ алерты",
            description = "Возвращает список CJ с BI и шагами BI для сценариев алертинга/мониторинга. Заголовки не требуются (исключение в HeaderInterceptor)."
    )
    @ApiResponse(
            responseCode = "200",
            description = "Список CJ для алертов",
            content = @Content(mediaType = "application/json", array = @ArraySchema(schema = @Schema(implementation = CjAlertsDto.class)))
    )
    public ResponseEntity<List<CjAlertsDto>> getCjAlerts() {
        List<CjAlertsDto> alerts = Objects.requireNonNullElseGet(cjAlertsService.getCjAlerts(), List::of);
        log.debug("Built cj alerts response, cjCount={}", alerts.size());
        return ResponseEntity.ok(alerts);
    }

    @CustomHeaders
    @GetMapping("/api/cx/v1/product/cj/{id}")
    @ApiStandardErrors
    @Operation(summary = "Получение CJ по id", description = "Возвращает полную CJ (v1) по идентификатору.")
    @ApiResponse(
            responseCode = "200",
            description = "CJ",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = CJFullDto.class))
    )
    public CJFullDto getCJById(@PathVariable Long id) {
        return cjService.getFullDtoById(id);
    }

    @CustomHeaders
    @GetMapping("/api/cx/v1/product/cj")
    @ApiStandardErrors
    @Operation(
            summary = "Список CJ (v1)",
            description = "Возвращает список CJ с фильтрацией по продукту, выборке (`sample`) и поиску по имени. Учитывает доступные пользователю продукты."
    )
    @ApiResponse(
            responseCode = "200",
            description = "Список CJ",
            content = @Content(mediaType = "application/json", array = @ArraySchema(schema = @Schema(implementation = CjResponseDto.class)))
    )
    public List<CjResponseDto> getCJ(@RequestParam(required = false) Long idProduct,
                                     @RequestParam(required = false, defaultValue = "ALL") String sample,
                                     @RequestParam(required = false, defaultValue = "") String search,
                                     @RequestHeader(value = USER_ID_HEADER) Long userId) {
        return cjService.getAll(idProduct, sample, search, userId);
    }

    @GetMapping("/api/cx/v1/cj/tags")
    @ApiStandardErrors
    @Operation(
            summary = "Список всех тегов CJ",
            description = "Возвращает дедуплицированный список названий тегов CJ (без повторений по name). "
                    + "Фильтрация по тегам выполняется на стороне фронта.")
    @ApiResponse(
            responseCode = "200",
            description = "Список названий тегов CJ",
            content = @Content(mediaType = "application/json", array = @ArraySchema(schema = @Schema(implementation = String.class))))
    public ResponseEntity<List<String>> getAllCjTags() {
        return ResponseEntity.ok(cjService.getAllTagNames());
    }

    @GetMapping("/api/cx/v2/product/cj")
    @ApiStandardErrors
    @Operation(
            summary = "Список CJ (v2)",
            description = "Версия v2 списка CJ. По `HeaderInterceptor` URI содержит `/v2/product/cj`. "
                    + "Параметр search — подстрока без учёта регистра по name, uniqueIdent и id; "
                    + "пустой или из пробелов возвращает весь список."
    )
    @ApiResponse(
            responseCode = "200",
            description = "Список CJ (v2)",
            content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = CjResponseDtoV2[].class),
                    examples = @ExampleObject(
                            value = "[{\"id\":1,\"name\":\"CJ example\",\"draft\":true,\"productId\":10,\"uniqueIdent\":\"CJ-1\"}]"))
    )
    public List<CjResponseDtoV2> getCJv2(
            @RequestParam(name = "product-id", required = false) Long idProduct,
            @RequestParam(required = false, defaultValue = "ALL") String sample,
            @Parameter(
                    description = "Необязательный поиск по подстроке без учёта регистра одновременно "
                            + "по name, uniqueIdent и id (строковое представление). "
                            + "Пробелы по краям обрезаются; пустое значение не фильтрует."
            )
            @RequestParam(required = false, defaultValue = "") String search) {
        return cjService.getAllv2(idProduct, sample, search);
    }

    @GetMapping("/api/cx/v3/product/cj")
    @ApiStandardErrors
    @ApiErrorCodes({400})
    @Operation(
            summary = "Список CJ (v3)",
            description = "Список CJ с пагинацией. Сначала применяются фильтры (И), затем срез. "
                    + "search — подстрока без учёта регистра по name, uniqueIdent и id; "
                    + "пустой или из пробелов не фильтрует. "
                    + "bpmn=true — только BPMN; bpmn=false — только BEEATLAS; без параметра — все. "
                    + "hasDashboard=true — только с непустым dashboardLink. "
                    + "tags — ИЛИ по точным именам тегов; categories — И по id категорий "
                    + "(CJ должен быть связан со всеми переданными; у каждого id раскрываются потомки в дереве). "
                    + "criticality — мультивыбор grade критерия criticality через запятую (например 3,4) "
                    + "или none (только без оценки); нельзя смешивать none и grade. "
                    + "В каждом элементе items — categories, criteria, cjType, cjStatus, dateStartPlan, dateEndPlan, userStory."
    )
    @ApiResponse(
            responseCode = "200",
            description = "Срез списка CJ и общее число отобранных",
            content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = CjPageDto.class),
                    examples = @ExampleObject(
                            value = "{\"total\":1,\"items\":[{\"id\":1,\"name\":\"CJ example\",\"draft\":true,\"productId\":10,\"uniqueIdent\":\"CJ-1\"}]}"))
    )
    public CjPageDto getCJv3(@RequestParam(name = "product-id", required = false) Long idProduct,
                             @RequestParam(required = false, defaultValue = "ALL") String sample,
                             @Parameter(
                                     description = "Необязательный поиск по подстроке без учёта регистра одновременно "
                                             + "по name, uniqueIdent и id (строковое представление). "
                                             + "Пробелы по краям обрезаются; пустое значение не фильтрует."
                             )
                             @RequestParam(required = false, defaultValue = "") String search,
                             @RequestParam(required = false) Boolean bpmn,
                             @RequestParam(required = false) Boolean hasDashboard,
                             @RequestParam(required = false) List<String> tags,
                             @RequestParam(required = false) List<Long> categories,
                             @Parameter(
                                     description = "Фильтр по grade критерия criticality: значения через запятую "
                                             + "(например 3,4) или none — только неоценённые. "
                                             + "none нельзя комбинировать с grade."
                             )
                             @RequestParam(required = false) String criticality,
                             @RequestParam(required = false) String limit,
                             @RequestParam(required = false) String offset) {
        return cjService.getAllv3(idProduct, sample, search, bpmn, hasDashboard, tags, categories,
                criticality, limit, offset);
    }

    @ApiStandardErrors
    @ApiErrorCodes({400, 401, 403, 404, 502, 500})
    @GetMapping("/api/cx/v2/product/cj/{id}")
    @Operation(
            summary = "Получение CJ по id (v2)",
            description = "Возвращает полную CJ (v2) по идентификатору. У каждого biStep — связанные e2e и useCases. "
                    + "В ответе также categories (id, name, parentId), criteria (оценки по критериям) и атрибуты классификации: "
                    + "cjType, cjStatus, dateStartPlan, dateEndPlan, userStory. Без оценок — criteria: [].")
    @ApiResponse(
            responseCode = "200",
            description = "CJ (v2)",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = CJFullDtoV3.class)))
    @ApiResponse(
            responseCode = "502",
            description = "Сервис product или project недоступен",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorMessageDto.class)))
    public CJFullDtoV3 getCJByIdV3(@PathVariable Long id) {
        return cjService.getFullDtoByIdV3(id);
    }

    @GetMapping("/api/cx/v1/cj/e2e")
    @ApiStandardErrors
    @Operation(
            summary = "CJ, связанные с e2e и use case",
            description = "Возвращает дерево CJ → BI → bi_steps для Customer Journey, "
                    + "связанных с e2e и/или use case. У каждого шага — e2eCodes и useCases.")
    @ApiResponse(
            responseCode = "200",
            description = "Список CJ с BI и шагами; у bi_step — e2eCodes и useCases",
            content = @Content(mediaType = "application/json", array = @ArraySchema(schema = @Schema(implementation = CjE2eDto.class))))
    public ResponseEntity<List<CjE2eDto>> getCjLinkedToE2e() {
        return ResponseEntity.ok(cjE2eService.getCjLinkedToE2e());
    }

    @CustomHeaders
    @PostMapping(value = "/api/cx/v1/bpmn/cj", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ApiStandardErrors
    @ApiErrorCodes({400, 401, 403, 502, 500})
    @Operation(
            summary = "Атомарное создание CJ из BPMN-файла",
            description = "Принимает multipart: file (.bpmn, до 200 КБ) + атрибуты карточки "
                    + "(включая cjType, cjStatus, dateStartPlan, dateEndPlan, userStory, categories, link). "
                    + "link — необязательный part с JSON-массивом [{url, descr}] (Content-Type: application/json "
                    + "или JSON-строка); если не передан — CJ без ссылок. "
                    + "Сначала валидирует BPMN и link, затем создаёт черновик (bpmn=true), сохраняет ссылки, "
                    + "файл в doc-service и применяет структуру. Невалидный файл/link не создаёт сущностей. "
                    + "Ответ — { id }. Требуется право EDIT_ARTIFACT; роль СХ не проверяется."
    )
    @ApiResponse(
            responseCode = "201",
            description = "CJ создан",
            content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = CjIdResponseDto.class),
                    examples = @ExampleObject(value = "{\"id\":1}"))
    )
    public ResponseEntity<CjIdResponseDto> createCjFromBpmnFile(
            @RequestPart("file") MultipartFile file,
            @ModelAttribute CjBpmnCreateForm form,
            @RequestHeader(value = USER_ID_HEADER) Long userId) {
        CjIdResponseDto body = cjBpmnCreateService.createFromBpmnFile(file, form, userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }

    @CustomHeaders
    @PatchMapping("/api/cx/v1/bpmn/cj/{id}")
    @ResponseBody
    @ApiStandardErrors
    @Operation(
            summary = "Обновление CJ из BPMN",
            description = "Обновляет CJ, подтягивая BPMN из document-service и применяя изменения. Требуется доступ к продукту и право редактирования."
    )
    @ApiResponse(responseCode = "200", description = "CJ обновлён из BPMN")
    public ResponseEntity<Void> updateCJ(@PathVariable Long id,
                                         @RequestHeader(value = USER_ID_HEADER) Long userId) {
        cJimportFromBpmnService.importFromBpmnUpdate(id, userId);
        return ResponseEntity.status(HttpStatus.OK).build();
    }

    @CustomHeaders
    @PostMapping("/api/cx/v1/bpmn/cj/{id}")
    @ResponseBody
    @ApiStandardErrors
    @Operation(
            summary = "Применение BPMN к существующему CJ",
            description = "Применяет BPMN из document-service к уже созданному CJ."
    )
    @ApiResponse(responseCode = "200", description = "Структура BPMN применена к CJ")
    public ResponseEntity<Void> createCJ(@PathVariable Long id,
                                         @RequestHeader(value = USER_ID_HEADER) Long userId) {
        cJimportFromBpmnService.importFromBpmnCreate(id, userId);
        return ResponseEntity.status(HttpStatus.OK).build();
    }

    @CustomHeaders
    @PatchMapping("/api/cx/v1/cj/{id}/attributes")
    @ApiStandardErrors
    @ApiErrorCodes({400, 401, 403, 404, 500})
    @Operation(
            summary = "Частичное обновление атрибутов карточки CJ",
            description = "Обновляет атрибуты карточки (name, user_portrait, тип, статус, даты, user story, "
                    + "категории, теги, владельцы, продукт, дашборд) без проверки роли СХ. "
                    + "Состав CJ (этапы, входящие BI) не меняется. "
                    + "Отсутствие поля — не менять; categories/techOwners: [] снимает все привязки. "
                    + "Требуется право EDIT_ARTIFACT."
    )
    @ApiResponse(responseCode = "200", description = "Атрибуты обновлены")
    public ResponseEntity<Void> patchCjAttributes(
            @PathVariable Long id,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    required = false,
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = CjAttributesPatchDto.class),
                            examples = @ExampleObject(
                                    value = "{\"name\":\"CJ example\",\"userPortrait\":\"portrait\"}")))
            @RequestBody(required = false) CjAttributesPatchDto body,
            @RequestHeader(value = USER_ID_HEADER) Long userId) {
        cjService.patchAttributes(id, body, userId);
        return ResponseEntity.ok().build();
    }

    @CustomHeaders
    @PostMapping("/api/cx/v1/product/cj")
    @ResponseBody
    @ApiStandardErrors
    @Operation(
            summary = "Создание CJ",
            description = "Создаёт CJ ручной нотации. Продукт (`id_product` в теле) необязателен. Автор берётся из `user-id`. "
                    + "Опционально принимает классификацию: cjType, cjStatus, dateStartPlan, dateEndPlan, userStory, categories. "
                    + "categories пустой или отсутствует — CJ без категорий. "
                    + "Опционально link: [{url, descr}] — ссылки сохраняются в cj_link; отсутствует/null/[] — без ссылок. "
                    + "В ответе — созданный CJ с атрибутами классификации (без link; чтение — GET v2). "
                    + "Роли модуля СХ (CX_SPECIALIST / CX_ADMINISTRATOR / ADMINISTRATOR).",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    required = true,
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = CJTagsDto.class),
                            examples = @ExampleObject(
                                    value = "{\"name\":\"CJ example\",\"user_portrait\":\"portrait\",\"draft\":true,\"id_product\":10,"
                                            + "\"link\":[{\"url\":\"https://example.com/bfd\",\"descr\":\"БФТ процесса\"}]}")))
    )
    @ApiResponse(
            responseCode = "200",
            description = "Созданный CJ",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = CjResponseDto.class))
    )
    public ResponseEntity<CjResponseDto> createCJ(@RequestHeader(value = USER_ID_HEADER) Long userId,
                                                  @RequestBody CJTagsDto cj) {
        return ResponseEntity.status(HttpStatus.OK).body(cjService.createNewCJ(cj, userId));
    }

    @CustomHeaders
    @PutMapping("/api/cx/v1/product/cj/{id}")
    @ResponseBody
    @ApiStandardErrors
    @Operation(
            summary = "Полная замена CJ (PUT)",
            description = "Заменяет атрибуты CJ. Если CJ опубликован — вернёт 409. Требуется право `EDIT_ARTIFACT`.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    required = false,
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = CJTagsDto.class),
                            examples = @ExampleObject(
                                    value = "{\"name\":\"CJ example\",\"user_portrait\":\"portrait\",\"draft\":true,\"idProduct\":10}")))
    )
    @ApiResponse(
            responseCode = "200",
            description = "Обновлённый CJ",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = CjResponseDto.class))
    )
    public ResponseEntity<CjResponseDto> editCJById(@PathVariable Long id, @RequestBody(required = false) CJTagsDto cjDto) {
        if (cjDto == null) {
            return ResponseEntity.ok().build();
        }
        CJ currentCJ = cjService.getById(id);
        if (currentCJ == null) {
            throw new NotFoundException("CJ с id = " + id + " не найден");
        }
        if (currentCJ.isBDraft() || Boolean.TRUE.equals(cjDto.getBDraft())) {
            return ResponseEntity.status(HttpStatus.OK)
                    .header("content-type", MediaType.APPLICATION_JSON_VALUE)
                    .body(cjService.replaceCJ(currentCJ, cjDto));
        } else {
            throw new ConflictException("CJ с id = " + id + " находится в статусе Опубликован. Редактирование невозможно.");
        }
    }

    @CustomHeaders
    @PatchMapping("/api/cx/v1/product/cj/{id}")
    @ResponseBody
    @ApiStandardErrors
    @Operation(
            summary = "Частичное обновление CJ (PATCH)",
            description = "Частично обновляет атрибуты карточки ручной нотации: name, user_portrait, продукт, draft, "
                    + "теги, владельцы, а также классификацию — cjType, cjStatus, dateStartPlan, dateEndPlan, "
                    + "userStory, categories, link. Отсутствие поля — не менять; null для скаляров — очистить; "
                    + "categories: [] снимает все привязки. "
                    + "link отсутствует/null — набор ссылок не меняется; link: [] — удалить все; "
                    + "link: [...] — полная замена (delete all + insert). "
                    + "Состав CJ (этапы, BI) не меняется. Если CJ опубликован — 409. "
                    + "Роли модуля СХ (CX_SPECIALIST / CX_ADMINISTRATOR / ADMINISTRATOR).",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    required = true,
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = CJTagsDto.class),
                            examples = @ExampleObject(
                                    value = "{\"name\":\"CJ example\",\"draft\":true,"
                                            + "\"link\":[{\"url\":\"https://example.com/bfd\",\"descr\":\"БФТ процесса\"}]}")))
    )
    @ApiResponse(
            responseCode = "200",
            description = "Обновлённый CJ",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = CjResponseDto.class))
    )
    public ResponseEntity<CjResponseDto> updateCJById(@PathVariable Long id, @RequestBody CJTagsDto cjDto) {
        CJ currentCJ = cjService.getById(id);
        if (currentCJ == null) {
            throw new NotFoundException("CJ с id = " + id + " не найден");
        }
        if (currentCJ.isBDraft() || Boolean.TRUE.equals(cjDto.getBDraft())) {
            return ResponseEntity.ok(cjService.patchCJ(currentCJ, cjDto));
        } else {
            throw new ConflictException("CJ с id = " + id + " находится в статусе Опубликован. Редактирование невозможно.");
        }
    }

    @CustomHeaders
    @DeleteMapping("/api/cx/v1/product/cj/{id}")
    @ResponseBody
    @ApiStandardErrors
    @Operation(
            summary = "Удаление CJ",
            description = "Удаляет CJ. Требуется право `DELETE_ARTIFACT`, CJ должен быть в черновике."
    )
    @ApiResponse(responseCode = "200", description = "CJ удалён")
    public ResponseEntity<Void> deleteCJById(@PathVariable Long id) {
        CJ currentCJ = cjService.getById(id);
        if (currentCJ == null) {
            throw new NotFoundException("CJ с id = " + id + " не найден");
        }
        if (currentCJ.isBDraft()) {
            cjService.deleteCJbyId(currentCJ);
            return ResponseEntity.status(HttpStatus.OK).build();
        } else {
            throw new ConflictException("CJ с id = " + id + " находится в статусе Опубликован. Удаление невозможно.");
        }
    }

    @PatchMapping("/api/v1/cj/{id}")
    @ResponseBody
    @ApiStandardErrors
    @Operation(
            summary = "Сохранение ссылки на дашборд CJ",
            description = "Сохраняет/обновляет ссылку на дашборд мониторинга CJ. Заголовки не требуются (исключение в HeaderInterceptor: `/api/v1/cj/`).",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    required = true,
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = DashboardLinkDTO.class),
                            examples = @ExampleObject(
                                    value = "{\"dashboardLink\":\"https://dashboard.example/cj/1\"}")))
    )
    @ApiResponse(responseCode = "200", description = "Ссылка сохранена")
    public ResponseEntity<Void> savingLinkCJ(@PathVariable Long id,
                                             @RequestBody DashboardLinkDTO dashboardLinkDTO) {
        cjService.savingLink(id, dashboardLinkDTO);
        return ResponseEntity.status(HttpStatus.OK).build();
    }
}