package uk.gov.hmcts.reform.lib.domain;

import java.util.LinkedList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static uk.gov.hmcts.reform.lib.util.ExcelAdapterConstants.REQUEST_COMPLETED_SUCCESSFULLY;
import static uk.gov.hmcts.reform.lib.util.ExcelAdapterConstants.REQUEST_FAILED_FILE_UPLOAD_JSR;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.cfg.ConstructorDetector;
import tools.jackson.databind.json.JsonMapper;
import uk.gov.hmcts.reform.lib.util.FileUploadResponseUtil;

class CommonFileUploadResponseJackson3RoundTripTest {

    private static final String SUCCESS_GOLDEN_JSON = """
        {
          "message" : "Request Completed Successfully",
          "message_details" : "2 record(s) uploaded",
          "error_details" : null
        }
        """;

    private static final String FAILURE_GOLDEN_JSON = """
        {
          "message" : "Request completed with partial success. Some records failed during validation and were ignored.",
          "message_details" : "1 record(s) failed and 1 record(s) uploaded",
          "error_details" : [ {
            "row_id" : "2",
            "field_in_error" : "epimms_id",
            "error_description" : "must not be blank"
          } ]
        }
        """;

    private JsonMapper jackson3Mapper;

    @BeforeEach
    void setUp() {
        // Match the Boot 3 parity customizer recommended for HMCTS Boot 4 consumers.
        jackson3Mapper = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .constructorDetector(
                ConstructorDetector.DEFAULT.withAllowImplicitWithDefaultConstructor(false))
            .build();
    }

    @Test
    void successPayload_roundTripsWithSnakeCaseNames() {
        CommonFileUploadResponse original = CommonFileUploadResponse.builder()
            .message(REQUEST_COMPLETED_SUCCESSFULLY)
            .detailedMessage("2 record(s) uploaded")
            .build();

        String json = jackson3Mapper.writeValueAsString(original);

        assertThat(json).contains("\"message\"");
        assertThat(json).contains("\"message_details\"");
        assertThat(json).doesNotContain("\"detailedMessage\"");
        assertThat(json).contains("\"error_details\"");

        CommonFileUploadResponse roundTripped =
            jackson3Mapper.readValue(json, CommonFileUploadResponse.class);

        assertThat(roundTripped.getMessage()).isEqualTo(REQUEST_COMPLETED_SUCCESSFULLY);
        assertThat(roundTripped.getDetailedMessage()).isEqualTo("2 record(s) uploaded");
        assertThat(roundTripped.getErrorDetails()).isNull();
    }

    @Test
    void failurePayload_roundTripsNestedErrorDetailsWithSnakeCaseNames() {
        JsrFileErrors error = JsrFileErrors.builder()
            .rowId("2")
            .filedInError("epimms_id")
            .errorDescription("must not be blank")
            .build();
        LinkedList<JsrFileErrors> errors = new LinkedList<>();
        errors.add(error);

        CommonFileUploadResponse original = CommonFileUploadResponse.builder()
            .message(REQUEST_FAILED_FILE_UPLOAD_JSR)
            .detailedMessage("1 record(s) failed and 1 record(s) uploaded")
            .errorDetails(errors)
            .build();

        String json = jackson3Mapper.writeValueAsString(original);

        assertThat(json).contains("\"error_details\"");
        assertThat(json).contains("\"row_id\"");
        assertThat(json).contains("\"field_in_error\"");
        assertThat(json).contains("\"error_description\"");
        assertThat(json).doesNotContain("\"rowId\"");
        assertThat(json).doesNotContain("\"filedInError\"");
        assertThat(json).doesNotContain("\"errorDescription\"");
        assertThat(json).doesNotContain("\"detailedMessage\"");

        CommonFileUploadResponse roundTripped =
            jackson3Mapper.readValue(json, CommonFileUploadResponse.class);

        assertThat(roundTripped.getMessage()).isEqualTo(REQUEST_FAILED_FILE_UPLOAD_JSR);
        assertThat(roundTripped.getDetailedMessage())
            .isEqualTo("1 record(s) failed and 1 record(s) uploaded");
        assertThat(roundTripped.getErrorDetails()).hasSize(1);
        assertThat(roundTripped.getErrorDetails().get(0).getRowId()).isEqualTo("2");
        assertThat(roundTripped.getErrorDetails().get(0).getFiledInError()).isEqualTo("epimms_id");
        assertThat(roundTripped.getErrorDetails().get(0).getErrorDescription())
            .isEqualTo("must not be blank");
    }

    @Test
    void goldenFixtures_deserializeToExpectedValues() {
        CommonFileUploadResponse success =
            jackson3Mapper.readValue(SUCCESS_GOLDEN_JSON, CommonFileUploadResponse.class);
        assertThat(success.getMessage()).isEqualTo(REQUEST_COMPLETED_SUCCESSFULLY);
        assertThat(success.getDetailedMessage()).isEqualTo("2 record(s) uploaded");
        assertThat(success.getErrorDetails()).isNull();

        CommonFileUploadResponse failure =
            jackson3Mapper.readValue(FAILURE_GOLDEN_JSON, CommonFileUploadResponse.class);
        assertThat(failure.getMessage()).isEqualTo(REQUEST_FAILED_FILE_UPLOAD_JSR);
        assertThat(failure.getDetailedMessage())
            .isEqualTo("1 record(s) failed and 1 record(s) uploaded");
        assertThat(failure.getErrorDetails()).hasSize(1);
        assertThat(failure.getErrorDetails().get(0).getRowId()).isEqualTo("2");
        assertThat(failure.getErrorDetails().get(0).getFiledInError()).isEqualTo("epimms_id");
        assertThat(failure.getErrorDetails().get(0).getErrorDescription())
            .isEqualTo("must not be blank");
    }

    @Test
    void defaultJackson3Mapper_roundTripsMultiConstructorLombokDtos() {
        JsonMapper defaultMapper = JsonMapper.builder().build();

        JsrFileErrors error = JsrFileErrors.builder()
            .rowId("1")
            .filedInError("region")
            .errorDescription("invalid")
            .build();
        LinkedList<JsrFileErrors> errors = new LinkedList<>();
        errors.add(error);

        CommonFileUploadResponse original = CommonFileUploadResponse.builder()
            .message(REQUEST_FAILED_FILE_UPLOAD_JSR)
            .detailedMessage("1 record(s) failed")
            .errorDetails(errors)
            .build();

        CommonFileUploadResponse roundTripped = defaultMapper.readValue(
            defaultMapper.writeValueAsString(original),
            CommonFileUploadResponse.class);

        assertThat(roundTripped).isEqualTo(original);
    }

    @Test
    void fileUploadResponseUtil_producesPayloadThatRoundTrips() {
        CommonExceptionEntity exception = CommonExceptionEntity.builder()
            .excelRowId("3")
            .fieldInError("court_name")
            .errorDescription("size must be between 0 and 128")
            .build();

        CommonFileUploadResponse response =
            FileUploadResponseUtil.createResponse(2, List.of(exception));

        String json = jackson3Mapper.writeValueAsString(response);
        assertThat(json).contains("\"message_details\"");
        assertThat(json).contains("\"error_details\"");
        assertThat(json).contains("\"row_id\":\"3\"");
        assertThat(json).doesNotContain("\"detailedMessage\"");

        CommonFileUploadResponse roundTripped =
            jackson3Mapper.readValue(json, CommonFileUploadResponse.class);

        assertThat(roundTripped.getMessage()).isEqualTo(REQUEST_FAILED_FILE_UPLOAD_JSR);
        assertThat(roundTripped.getErrorDetails()).hasSize(1);
        assertThat(roundTripped.getErrorDetails().get(0).getRowId()).isEqualTo("3");
        assertThat(roundTripped.getErrorDetails().get(0).getFiledInError()).isEqualTo("court_name");
    }

    @Test
    void rowDomain_rowIdIsIgnoredByJackson3() {
        RowDomain row = new RowDomain() {
        };
        row.setRowId(99L);

        String json = jackson3Mapper.writeValueAsString(row);
        assertThat(json).doesNotContain("rowId");
        assertThat(json).doesNotContain("99");
    }
}
