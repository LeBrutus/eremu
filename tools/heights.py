"""World-height constants for the JSON generator. Must match com.realterra.worldgen.TerrainConstants."""
MIN_Y = -512
HEIGHT = 1536
MAX_Y = MIN_Y + HEIGHT  # exclusive
SEA_LEVEL = 63
DEEPSLATE_BOTTOM, DEEPSLATE_TOP = -16, 0
DENSITY_SCALE = 32.0
VERTICAL_SCALE_DESIGN = 2.5  # ore mapping above sea level (mountains are this much taller than vanilla)


def map_vanilla_y(y):
    """Map a vanilla Overworld Y (-64..320) onto this world: depth stretched 8x below 0, height 2.5x above sea level."""
    if y <= 0:
        return round(y * (MIN_Y / -64.0))
    if y <= SEA_LEVEL:
        return y
    return round(SEA_LEVEL + (y - SEA_LEVEL) * VERTICAL_SCALE_DESIGN)
