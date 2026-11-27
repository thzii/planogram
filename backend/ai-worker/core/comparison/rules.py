"""Rules operations for planogram comparison."""

UNKNOWN_PRODUCTS = (None, "", "UNKNOWN")


def _known(product_id):
    return product_id not in UNKNOWN_PRODUCTS
