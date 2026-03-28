from package_gui_analyzer_webui.parser import extract_json_payload


def test_extract_json_payload_from_logcat_line() -> None:
    line = '03-16 22:00:00.000  1111  2222 I AccessTree: {"type":"snapshot_end","snapshotId":1,"timestamp":2,"nodeCount":3}'
    parsed = extract_json_payload(line)
    assert parsed is not None
    raw_json, payload = parsed
    assert raw_json == '{"type":"snapshot_end","snapshotId":1,"timestamp":2,"nodeCount":3}'
    assert payload["type"] == "snapshot_end"
    assert payload["snapshotId"] == 1


def test_ignore_non_json_diagnostic_lines() -> None:
    assert extract_json_payload("03-16 22:00:00.000  1111  2222 I AccessTree: Service connected") is None
    assert extract_json_payload("--------- beginning of main") is None
