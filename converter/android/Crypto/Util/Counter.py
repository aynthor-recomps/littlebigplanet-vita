def new(nbits, initial_value=1):
    assert nbits == 128
    return initial_value.to_bytes(16, "big")
