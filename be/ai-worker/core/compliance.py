"""Pure quantity/presence comparison; geometric observations are not placement proof.

No row boundaries, expectedOrder convention, position grammar, or KPI rule evaluator
exists in the current contract. Those dimensions remain explicitly unassessed.
"""
from collections import Counter, defaultdict


def observe_geometry(detections):
    """Top-to-bottom groups with a shared vertical bbox intersection, then center-X order.

    This is an observation of visible objects, not a mapping to layout.rows. Empty
    rows, perspective and uneven heights cannot be recovered from this contract.
    Unknown objects participate in row grouping; only recognized objects get order.
    """
    groups = []
    def key(d):
        b = d['bbox']
        return (b['y'] + b['h'] / 2, b['x'] + b['w'] / 2, d['objectID'])
    for detection in sorted(detections, key=key):
        box = detection['bbox']
        center = box['y'] + box['h'] / 2
        if groups and groups[-1]['top'] <= center <= groups[-1]['bottom']:
            group = groups[-1]
            group['top'] = max(group['top'], box['y'])
            group['bottom'] = min(group['bottom'], box['y'] + box['h'])
            group['items'].append(detection)
        else:
            groups.append({'top': box['y'], 'bottom': box['y'] + box['h'], 'items': [detection]})
    observations = {}
    for row, group in enumerate(groups, 1):
        recognized = sorted((d for d in group['items'] if d.get('productID') not in (None, '', 'UNKNOWN')),
                            key=lambda d: (d['bbox']['x'] + d['bbox']['w'] / 2, key(d)))
        orders = {d['objectID']: order for order, d in enumerate(recognized, 1)}
        for d in group['items']:
            observations[d['objectID']] = (row, orders.get(d['objectID']))
    return observations


def compare_planogram(planogram, detections, candidate_ids=None):
    products = planogram.get('products') or []
    expected = {}
    for product in products:
        pid = product.get('productId')
        if not pid or pid in expected:
            raise ValueError('Expected products require unique productId values')
        for field, minimum in [('expectedQuantity', 0), ('expectedRow', 1), ('expectedOrder', 1)]:
            value = product.get(field)
            if value is not None and (type(value) is not int or value < minimum):
                raise ValueError(f'Invalid {field} for {pid}')
        expected[pid] = product
    if len({d['objectID'] for d in detections}) != len(detections):
        raise ValueError('Duplicate detection objectID')
    observed = observe_geometry(detections)
    recognized = [d for d in detections if d.get('productID') not in (None, '', 'UNKNOWN')]
    counts = Counter(d['productID'] for d in recognized)
    by_product = defaultdict(list)
    for d in recognized:
        by_product[d['productID']].append(d)
    limitations = ['Observed rows/orders are geometric groups, not validated planogram placement.']
    if any(p.get('expectedRow') is not None or p.get('expectedOrder') is not None or p.get('expectedPosition') not in (None, '') for p in products):
        limitations.append('Placement expectations are present but have insufficient authoritative semantics.')
    configured = bool(planogram.get('kpiRules') or planogram.get('targetMetrics'))
    if configured:
        limitations.append('Configured KPI rules/targets have no evaluator in the current source; overall score unavailable.')
    if planogram.get('competitorProducts'):
        configured = True
        limitations.append('Competitor assignments are not assessed by the organization-product recognizer.')
    if not products:
        limitations.append('No expected products; compliance score unavailable.')
    missing_candidates = set(expected) - set(candidate_ids) if candidate_ids is not None else set()
    if missing_candidates:
        limitations.append('Reference embeddings unavailable for: ' + ', '.join(sorted(missing_candidates)))
    quantities_known = all(p.get('expectedQuantity') is not None for p in products)
    if not quantities_known:
        limitations.append('Some expected quantities are unspecified; quantity score unavailable. Presence is assessed separately.')
    expected_units = sum(p['expectedQuantity'] for p in products) if quantities_known else None
    matched_units = sum(min(counts[pid], p['expectedQuantity']) for pid, p in expected.items()) if quantities_known else None
    missing_units = expected_units - matched_units if quantities_known else None
    extra_units = sum(count for pid, count in counts.items() if pid not in expected)
    extra_units += sum(max(0, counts[pid] - p['expectedQuantity']) for pid, p in expected.items() if p.get('expectedQuantity') is not None)
    quantity_score = (100 * matched_units / expected_units) if expected_units and not missing_candidates else None
    placement_requested = any(p.get('expectedRow') is not None or p.get('expectedOrder') is not None or p.get('expectedPosition') not in (None, '') for p in products)
    overall = quantity_score if not placement_requested and not configured else None
    product_results = []
    for pid in sorted(set(expected) | set(counts)):
        p = expected.get(pid)
        actual = counts[pid]
        quantity = p.get('expectedQuantity') if p else None
        assessable = pid not in missing_candidates
        missing = max(0, quantity - actual) if quantity is not None and assessable else None
        extra = actual if p is None else max(0, actual - quantity) if quantity is not None else None
        if not assessable:
            status = 'UNAVAILABLE'
        elif p is None:
            status = 'EXTRA'
        elif quantity is None:
            status = 'PRESENT' if actual else 'MISSING'
        elif actual == quantity:
            status = 'QUANTITY_MATCH'
        elif actual < quantity:
            status = 'MISSING' if actual == 0 else 'SHORTAGE'
        else:
            status = 'EXCESS'
        product_results.append({
            'productId': pid, 'productName': p.get('productName') if p else None,
            'expectedQuantity': quantity, 'actualQuantity': actual,
            'expectedRow': p.get('expectedRow') if p else None,
            'expectedOrder': p.get('expectedOrder') if p else None,
            'expectedPosition': p.get('expectedPosition') if p else None,
            'observedRows': sorted({observed[d['objectID']][0] for d in by_product[pid]}),
            'observedOrders': [observed[d['objectID']][1] for d in sorted(by_product[pid], key=lambda d: observed[d['objectID']])],
            'missingQuantity': missing, 'extraQuantity': extra, 'status': status,
            'placementStatus': 'UNAVAILABLE',
        })
    statuses = {}
    for pid, objects in by_product.items():
        p = expected.get(pid)
        quantity = p.get('expectedQuantity') if p else None
        ordered = sorted(objects, key=lambda d: (*observed[d['objectID']], d['objectID']))
        for i, d in enumerate(ordered):
            statuses[d['objectID']] = 'EXTRA' if p is None or (quantity is not None and i >= quantity) else 'EXPECTED_PRODUCT'
    unknown = len(detections) - len(recognized)
    result = {
        'modelVersion': 'quantity-presence-v1',
        'scoreScope': 'QUANTITY_ONLY', 'quantityScore': quantity_score,
        'expectedUnits': expected_units, 'matchedUnits': matched_units,
        'missingUnits': missing_units if not missing_candidates else None,
        'extraUnits': extra_units, 'unknownCount': unknown,
        'missingProductCount': sum(r['status'] == 'MISSING' for r in product_results) if not missing_candidates else None,
        'misplacedCount': None, 'products': product_results, 'limitations': limitations,
        'rowInferenceMethod': 'VISIBLE_BBOX_VERTICAL_INTERSECTION',
        'orderInferenceMethod': 'RECOGNIZED_CENTER_X_ASCENDING',
    }
    detection_results = {d['objectID']: {'detectedRowIndex': observed[d['objectID']][0],
        'detectedOrderIndex': observed[d['objectID']][1],
        'complianceStatus': statuses.get(d['objectID'], 'UNKNOWN')} for d in detections}
    kpis = [{'kpiType': 'QUANTITY_COVERAGE', 'score': quantity_score,
             'violationCount': missing_units if not missing_candidates else None, 'violationDetail': []},
            {'kpiType': 'EXTRA_UNITS', 'score': None, 'violationCount': extra_units, 'violationDetail': []},
            {'kpiType': 'UNKNOWN_OBJECTS', 'score': None, 'violationCount': unknown,
             'violationDetail': [{'issueType': 'UNKNOWN', 'issueDescription': 'No product match above the recognition threshold',
                                  'causedByObjectId': d['objectID']} for d in detections if d.get('productID') in (None, '', 'UNKNOWN')]}]
    return result, detection_results, overall, (100 * len(recognized) / len(detections) if detections else None), kpis
