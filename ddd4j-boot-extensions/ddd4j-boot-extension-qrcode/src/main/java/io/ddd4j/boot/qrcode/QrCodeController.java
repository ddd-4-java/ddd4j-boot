package io.ddd4j.boot.qrcode;

import io.ddd4j.extension.qrcode.QrCodeService;
import io.ddd4j.extension.qrcode.batch.QrCodeBatchItem;
import io.ddd4j.extension.qrcode.batch.QrCodeBatchItemResult;
import io.ddd4j.extension.qrcode.batch.QrCodeBatchResult;
import io.ddd4j.extension.qrcode.command.DecodeQrCodeCommand;
import io.ddd4j.extension.qrcode.command.GenerateQrCodeCommand;
import io.ddd4j.extension.qrcode.model.QrCodeDecodeRequest;
import io.ddd4j.extension.qrcode.model.QrCodeRequest;
import io.ddd4j.extension.qrcode.result.QrCodeArtifact;
import io.ddd4j.extension.qrcode.result.QrCodeScanResult;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Objects;

/**
 * Opt-in QR code HTTP endpoints. Remote URL decoding is intentionally unsupported.
 */
@RestController
@RequestMapping("/qrcodes")
public class QrCodeController {

    private static final String PNG_DATA_URI_PREFIX = "data:image/png;base64,";

    private final QrCodeService service;
    private final QrCodeProperties properties;

    /**
     * 为渲染和识别接口绑定服务与请求限制。
     * @param service 二维码服务
     * @param properties 已绑定的配置属性
     */
    public QrCodeController(QrCodeService service, QrCodeProperties properties) {
        this.service = Objects.requireNonNull(service, "service must not be null");
        this.properties = Objects.requireNonNull(properties, "properties must not be null");
    }

    /**
     * {@return 包含PNG图片的响应}
     * @param input 待编码的内容和图片尺寸
     */
    @PostMapping(value = "/render", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<byte[]> render(@RequestBody RenderRequest input) {
        Objects.requireNonNull(input, "render request must not be null");
        QrCodeArtifact artifact = service.generate(GenerateQrCodeCommand.builder()
                .correlationId(input.getCorrelationId())
                .request(toRequest(input))
                .build());
        // 上游 QrCodeService 统一输出 PNG bytes
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .body(artifact.getOutput().getBytes());
    }

    /**
     * {@return 上传图片的二维码识别结果}
     * @param file 上传的二维码图片
     * @throws IOException 图片资源读取失败
     */
    @PostMapping(value = "/decode", consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public QrCodeScanResult decode(@RequestPart("file") MultipartFile file) throws IOException {
        Objects.requireNonNull(file, "file must not be null");
        if (file.getSize() > properties.getMaxUploadBytes()) {
            throw new IllegalArgumentException("QR code image exceeds configured upload limit");
        }
        return service.decode(DecodeQrCodeCommand.builder()
                .request(QrCodeDecodeRequest.from(file.getBytes()))
                .build());
    }

    /**
     * {@return 每项任务对应的图片地址或错误信息}
     * @param inputs 各条任务的标识及渲染参数
     */
    @PostMapping(value = "/batch", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public List<BatchItemResponse> batch(@RequestBody List<BatchRenderRequest> inputs) {
        Objects.requireNonNull(inputs, "batch requests must not be null");
        List<QrCodeBatchItem> items = new ArrayList<>(inputs.size());
        for (BatchRenderRequest input : inputs) {
            Objects.requireNonNull(input, "batch request must not be null");
            Objects.requireNonNull(input.getRequest(), "batch render request must not be null");
            items.add(QrCodeBatchItem.builder()
                    .itemId(input.getItemId())
                    .command(GenerateQrCodeCommand.builder()
                            .correlationId(input.getRequest().getCorrelationId())
                            .request(toRequest(input.getRequest()))
                            .build())
                    .build());
        }
        QrCodeBatchResult result = service.generateBatch(items);
        List<BatchItemResponse> response = new ArrayList<>(result.getItems().size());
        for (QrCodeBatchItemResult item : result.getItems()) {
            response.add(new BatchItemResponse(item.getItemId(), item.isSuccess(),
                    item.isSuccess() ? dataUri(item.getArtifact()) : null,
                    item.getErrorCode(), item.getErrorMessage()));
        }
        return response;
    }

    private QrCodeRequest toRequest(RenderRequest input) {
        Objects.requireNonNull(input, "render request must not be null");
        int width = input.getWidth() > 0 ? input.getWidth() : 300;
        int height = input.getHeight() > 0 ? input.getHeight() : 300;
        return new QrCodeRequest(input.getContent(), width, height);
    }

    private String dataUri(QrCodeArtifact artifact) {
        return PNG_DATA_URI_PREFIX + Base64.getEncoder().encodeToString(artifact.getOutput().getBytes());
    }

    /** 单张二维码的渲染参数。 */
    public static class RenderRequest {

        private String correlationId;
        private String content;
        private int width = 256;
        private int height = 256;

        /** {@return 请求关联标识} */
        public String getCorrelationId() {
            return correlationId;
        }

        /**
         * 设置请求关联标识。
         * @param correlationId 请求关联标识
         */
        public void setCorrelationId(String correlationId) {
            this.correlationId = correlationId;
        }

        /** {@return 二维码承载的内容} */
        public String getContent() {
            return content;
        }

        /**
         * 设置二维码承载的内容。
         * @param content 二维码承载的内容
         */
        public void setContent(String content) {
            this.content = content;
        }

        /** {@return 图片宽度（像素）} */
        public int getWidth() {
            return width;
        }

        /**
         * 设置图片宽度（像素）。
         * @param width 图片宽度（像素）
         */
        public void setWidth(int width) {
            this.width = width;
        }

        /** {@return 图片高度（像素）} */
        public int getHeight() {
            return height;
        }

        /**
         * 设置图片高度（像素）。
         * @param height 图片高度（像素）
         */
        public void setHeight(int height) {
            this.height = height;
        }
    }

    /** 批量渲染中的一项请求，通过任务标识关联结果。 */
    public static class BatchRenderRequest {

        private String itemId;
        private RenderRequest request;

        /** {@return 批次内的任务标识} */
        public String getItemId() {
            return itemId;
        }

        /**
         * 设置批次内的任务标识。
         * @param itemId 批次内的任务标识
         */
        public void setItemId(String itemId) {
            this.itemId = itemId;
        }

        /** {@return 单项二维码渲染请求} */
        public RenderRequest getRequest() {
            return request;
        }

        /**
         * 设置单项二维码渲染请求。
         * @param request 单项二维码渲染请求
         */
        public void setRequest(RenderRequest request) {
            this.request = request;
        }
    }

    /** 单项渲染结果，记录图片地址或错误信息。 */
    public static class BatchItemResponse {

        private final String itemId;
        private final boolean success;
        private final String dataUri;
        private final String errorCode;
        private final String errorMessage;

        /**
         * 记录批量渲染中一项任务的结果。
         * @param itemId 批次内的任务标识
         * @param success 本项任务的成功标志
         * @param dataUri 成功时返回的图片数据地址
         * @param errorCode 错误编码
         * @param errorMessage 失败说明
         */
        public BatchItemResponse(String itemId, boolean success, String dataUri,
                                 String errorCode, String errorMessage) {
            this.itemId = itemId;
            this.success = success;
            this.dataUri = dataUri;
            this.errorCode = errorCode;
            this.errorMessage = errorMessage;
        }

        /** {@return 批次内的任务标识} */
        public String getItemId() {
            return itemId;
        }

        /** {@return 本项任务的成功标志} */
        public boolean isSuccess() {
            return success;
        }

        /** {@return 成功时返回的图片数据地址} */
        public String getDataUri() {
            return dataUri;
        }

        /** {@return 错误编码} */
        public String getErrorCode() {
            return errorCode;
        }

        /** {@return 失败说明} */
        public String getErrorMessage() {
            return errorMessage;
        }
    }
}
