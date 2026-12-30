import json
import unittest
from importlib import import_module

basic = import_module("lambda.basic").lambda_handler
calorie = import_module("lambda.calorie").lambda_handler
breathing_capacity = import_module("lambda.breathing_capacity").lambda_handler


class CalculationHandlerTest(unittest.TestCase):
    def assert_response(self, response, status, body):
        self.assertEqual({"statusCode", "headers", "body"}, response.keys())
        self.assertEqual(status, response["statusCode"])
        self.assertEqual(
            {"Access-Control-Allow-Origin": "*", "Content-Type": "application/json"},
            response["headers"],
        )
        self.assertIsInstance(response["body"], str)
        decoded = json.loads(response["body"])
        self.assertIs(type(decoded["result"]), int)
        self.assertEqual(body, decoded)

    def assert_invalid_parameters(self, handler, valid_params, cases):
        for field, value, rule in cases:
            with self.subTest(field=field, value=value):
                params = {**valid_params, field: value}
                self.assert_response(
                    handler({"queryStringParameters": params}, None),
                    400,
                    {"result": 1, "detail": f"Invalid parameters. {field} {rule}."},
                )

    def test_basic_returns_bmi_and_standard_weight(self):
        # CALC-FR-001: floor3(65.2 / 1.705²) and floor3(22 × 1.705²).
        cases = [
            ("170.5", "65.2", 22.428, 63.954),
            # The API smoke test uses 170 cm. Binary floats put 22 × 1.7² just below 63.58.
            ("170", "60", 20.761, 63.579),
            # At 100 cm the BMI is the weight, so this distinguishes floor from rounding.
            ("100", "0.0019", 0.001, 22.0),
        ]
        for height, weight, bmi, standard_weight in cases:
            with self.subTest(height=height, weight=weight):
                self.assert_response(
                    basic({"queryStringParameters": {"height": height, "weight": weight}}, None),
                    200,
                    {
                        "result": 0,
                        "basic_health_info": {
                            "height": float(height),
                            "weight": float(weight),
                            "bmi": bmi,
                            "standard_weight": standard_weight,
                        },
                    },
                )

    def test_basic_rejects_invalid_height_and_weight(self):
        self.assert_invalid_parameters(
            basic,
            {"height": "170.5", "weight": "65.2"},
            [
                ("height", None, "is required"),
                ("weight", "not-a-number", "is required"),
                ("height", "0", "is positive"),
                ("weight", "-0.001", "is positive"),
            ],
        )

    def test_calorie_applies_gender_coefficients_and_accepts_age_zero(self):
        # CALC-FR-002 examples include binary float effects at the floor boundary.
        cases = [
            (0, 30, 170, 65, 500, 1604.687, 2104.687),
            (1, 30, 160, 50, 400, 1275.722, 1675.722),
            # floor3(463.274 + 495.989 + 447.593), then add 0.125 kcal.
            (1, 0, 160.1, 50.1, 0.125, 1406.856, 1406.981),
        ]
        for gender, age, height, weight, activity, base, total in cases:
            with self.subTest(gender=gender, age=age):
                data = {
                    "gender": gender,
                    "age": age,
                    "height": height,
                    "weight": weight,
                    "life_work_metabolism": activity,
                }
                event = {"queryStringParameters": {key: str(value) for key, value in data.items()}}
                self.assert_response(
                    calorie(event, None),
                    200,
                    {
                        "result": 0,
                        "calorie_calc_result": {
                            "base_metabolism": base,
                            "lost_calorie_per_day": total,
                        },
                        "user_data": data,
                    },
                )

    def test_calorie_rejects_out_of_range_and_malformed_parameters(self):
        self.assert_invalid_parameters(
            calorie,
            {
                "gender": "0",
                "age": "30",
                "height": "170",
                "weight": "65",
                "life_work_metabolism": "500",
            },
            [
                ("gender", "2", "is 0 or 1"),
                ("age", "-1", "is positive"),
                ("age", "30.0", "is required"),
                ("height", "0", "is positive"),
                ("weight", "0", "is positive"),
                ("life_work_metabolism", "0", "is positive"),
                ("life_work_metabolism", "NaN", "is required"),
            ],
        )

    def test_breathing_capacity_applies_gender_coefficients_and_accepts_age_zero(self):
        # CALC-FR-003: use the rounded prediction as the denominator for the percentage.
        cases = [
            (0, 30, 170, 4074.899, 85.891),
            (1, 30, 160, 3000.0, 83.333),
            # floor3(21.78 × 160.1), then floor3(2500 / 3486.978 × 100).
            (1, 0, 160.1, 3486.978, 71.695),
        ]
        for gender, age, height, prediction, percentage in cases:
            with self.subTest(gender=gender, age=age):
                data = {"gender": gender, "age": age, "height": height}
                event = {"queryStringParameters": {key: str(value) for key, value in data.items()}}
                self.assert_response(
                    breathing_capacity(event, None),
                    200,
                    {
                        "result": 0,
                        "breathing_capacity_calc_result": {
                            "predict_breathing_capacity": prediction,
                            "breathing_capacity_percentage": percentage,
                        },
                        "user_data": data,
                    },
                )

    def test_breathing_capacity_rejects_out_of_range_and_malformed_parameters(self):
        self.assert_invalid_parameters(
            breathing_capacity,
            {"gender": "1", "age": "30", "height": "160"},
            [
                ("gender", "2", "is 0 or 1"),
                ("age", "-1", "is positive"),
                ("age", "30.0", "is required"),
                ("height", "0", "is positive"),
                ("height", "NaN", "is required"),
            ],
        )

    def test_empty_query_returns_only_the_first_required_parameter(self):
        for handler, field in (
            (basic, "height"),
            (calorie, "gender"),
            (breathing_capacity, "gender"),
        ):
            for event in ({}, {"queryStringParameters": None}):
                with self.subTest(handler=handler.__module__, event=event):
                    self.assert_response(
                        handler(event, None),
                        400,
                        {"result": 1, "detail": f"Invalid parameters. {field} is required."},
                    )

    def test_rejects_infinite_measurements_with_the_field_name(self):
        basic_params = {"height": "170", "weight": "65"}
        demographics = {"gender": "0", "age": "30", "height": "170"}
        cases = (
            (basic, basic_params, ("height", "weight")),
            (
                calorie,
                {**demographics, "weight": "65", "life_work_metabolism": "500"},
                ("height", "weight", "life_work_metabolism"),
            ),
            (breathing_capacity, demographics, ("height",)),
        )
        for handler, params, fields in cases:
            with self.subTest(handler=handler.__module__):
                self.assert_invalid_parameters(
                    handler,
                    params,
                    [
                        (field, value, "must be finite")
                        for field in fields
                        for value in ("inf", "-inf", "1e999")
                    ],
                )

    def test_unrepresentable_calculations_return_bad_request(self):
        cases = (
            (basic, {"height": "1e-200", "weight": "65"}),
            (basic, {"height": "1e308", "weight": "65"}),
            (
                calorie,
                {
                    "gender": "0",
                    "age": "30",
                    "height": "170",
                    "weight": "65",
                    "life_work_metabolism": "1e308",
                },
            ),
            (
                calorie,
                {
                    "gender": "0",
                    "age": "1" + "0" * 350,
                    "height": "170",
                    "weight": "65",
                    "life_work_metabolism": "500",
                },
            ),
            (breathing_capacity, {"gender": "0", "age": "30", "height": "1e308"}),
        )
        for handler, params in cases:
            with self.subTest(handler=handler.__module__, params=params):
                self.assert_response(
                    handler({"queryStringParameters": params}, None),
                    400,
                    {"result": 1, "detail": "Invalid parameters. calculation is out of range."},
                )

    def test_breathing_capacity_rejects_zero_or_negative_prediction(self):
        for age, height in (("30", "0.00001"), ("250", "170")):
            with self.subTest(age=age, height=height):
                self.assert_response(
                    breathing_capacity(
                        {"queryStringParameters": {"gender": "0", "age": age, "height": height}},
                        None,
                    ),
                    400,
                    {
                        "result": 1,
                        "detail": "Invalid parameters. predicted breathing capacity must be positive.",
                    },
                )

    def test_calorie_rejects_non_positive_base_metabolism(self):
        params = {
            "gender": "0",
            "age": "999",
            "height": "170",
            "weight": "65",
            "life_work_metabolism": "500",
        }
        self.assert_response(
            calorie({"queryStringParameters": params}, None),
            400,
            {"result": 1, "detail": "Invalid parameters. base metabolism must be positive."},
        )

    def test_unknown_query_parameter_does_not_change_success_response(self):
        basic_params = {"height": "170", "weight": "65"}
        demographics = {"gender": "0", "age": "30", "height": "170"}
        cases = (
            (basic, basic_params),
            (calorie, {**demographics, "weight": "65", "life_work_metabolism": "500"}),
            (breathing_capacity, demographics),
        )
        for handler, params in cases:
            with self.subTest(handler=handler.__module__):
                expected = handler({"queryStringParameters": params}, None)
                self.assertEqual(200, expected["statusCode"])
                self.assertEqual(
                    expected,
                    handler({"queryStringParameters": {**params, "unknown": "inf"}}, None),
                )
