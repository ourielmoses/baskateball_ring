extends Node2D

const GROUND_HEIGHT := 120.0
const BALL_RADIUS := 52.0
const GRAVITY := 2200.0
const TAP_PUSH_VY := -620.0
const FLOOR_RESTITUTION := 0.55
const FLOOR_BOUNCE_CUTOFF := 80.0

const VX := 280.0
const BALL_SCREEN_X_FRACTION := 0.25

const RING_SPACING_MIN := 720.0
const RING_SPACING_MAX := 980.0
const RING_RADIUS := 92.0 * 1.75
const RING_RIM_Y_SCALE := 0.52
const RING_THICKNESS := 34.0 * 1.75
const RING_VIEW_SKEW := -0.14
# ~75% less bouncy than the previous rim response.
const RING_RESTITUTION := 0.184
const RING_SPRING := 94.0
const RING_DEFLECT_BLEND := 0.28
const RING_MIN_FORWARD := 0.5
const FORWARD_RECOVER := 220.0
const RING_SEPARATION := 5.0
const RINGS_AHEAD := 6

var _cloud_offset: float = 0.0
var _gravity_on: bool = false
var _ball_screen: Vector2 = Vector2.ZERO
var _ball_world_x: float = 0.0
var _ball_vx: float = VX
var _ball_vy: float = 0.0
var _ball_ready: bool = false
var _rings: Array = []
var _next_ring_x: float = 0.0
var _rng := RandomNumberGenerator.new()


func _ready() -> void:
	_rng.randomize()
	_reset_world()
	get_tree().root.size_changed.connect(_on_resized)
	queue_redraw()


func _on_resized() -> void:
	if not _gravity_on:
		_reset_world()


func _reset_world() -> void:
	var size := get_viewport_rect().size
	if size.x <= 0.0 or size.y <= 0.0:
		_ball_ready = false
		return
	_ball_world_x = 0.0
	_ball_vx = VX
	_ball_vy = 0.0
	_ball_screen = Vector2(size.x * BALL_SCREEN_X_FRACTION, size.y * 0.42)
	_rings.clear()
	_next_ring_x = size.x * 0.42
	for i in range(RINGS_AHEAD):
		_spawn_ring()
	_ball_ready = true


func _floor_y() -> float:
	return get_viewport_rect().size.y - GROUND_HEIGHT


func _ball_screen_x() -> float:
	return get_viewport_rect().size.x * BALL_SCREEN_X_FRACTION


func _world_to_screen_x(world_x: float) -> float:
	return _ball_screen_x() + (world_x - _ball_world_x)


## Rim tube radius at mid-depth (left/right of the ellipse).
func _rim_tube_radius() -> float:
	return RING_THICKNESS * 0.45


## Only the left/right rim lie at the ball's depth; near/far (top/bottom) do not collide.
func _rim_side_centers(ring: Dictionary) -> Array:
	var cx: float = ring["world_x"]
	var cy: float = ring["center_y"]
	return [Vector2(cx - RING_RADIUS, cy), Vector2(cx + RING_RADIUS, cy)]


func _spawn_ring() -> void:
	var size := get_viewport_rect().size
	if _rings.is_empty():
		# First ring sits just ahead of the ball.
		pass
	else:
		_next_ring_x += _rng.randf_range(RING_SPACING_MIN, RING_SPACING_MAX)

	var rim_half: float = RING_RADIUS * RING_RIM_Y_SCALE + _rim_tube_radius()
	var min_y: float = 140.0 + rim_half
	var max_y: float = _floor_y() - BALL_RADIUS - 40.0
	# Sit 25% lower in the playable band (Godot Y grows downward).
	if max_y > min_y:
		var shift: float = (max_y - min_y) * 0.25
		min_y += shift
	var center_y: float
	if max_y > min_y:
		center_y = _rng.randf_range(min_y, max_y)
	else:
		center_y = size.y * 0.55

	_rings.append({"world_x": _next_ring_x, "center_y": center_y})


func _recycle_rings() -> void:
	var cull_x: float = _ball_world_x - 400.0
	var i: int = _rings.size() - 1
	while i >= 0:
		if _rings[i]["world_x"] < cull_x:
			_rings.remove_at(i)
		i -= 1
	while _rings.size() < RINGS_AHEAD:
		_spawn_ring()


func _process(delta: float) -> void:
	_cloud_offset += delta * 18.0
	if _gravity_on and _ball_ready:
		var prev_x: float = _ball_world_x
		var prev_y: float = _ball_screen.y

		_ball_vy += GRAVITY * delta
		_ball_vx = move_toward(_ball_vx, VX, FORWARD_RECOVER * delta)
		_ball_screen.y += _ball_vy * delta
		_ball_world_x += _ball_vx * delta

		_resolve_floor()
		_resolve_rings(prev_x, prev_y)
		_recycle_rings()
	queue_redraw()


func _resolve_floor() -> void:
	var min_center_y: float = _floor_y() - BALL_RADIUS
	if _ball_screen.y < min_center_y:
		return
	_ball_screen.y = min_center_y
	if _ball_vy > 0.0:
		_ball_vy = -_ball_vy * FLOOR_RESTITUTION
		if absf(_ball_vy) < FLOOR_BOUNCE_CUTOFF:
			_ball_vy = 0.0


func _ball_hit_rim_side(ring: Dictionary, ball_x: float, ball_y: float) -> Dictionary:
	var ball_c := Vector2(ball_x, ball_y)
	var min_dist: float = BALL_RADIUS + _rim_tube_radius()
	var best_depth: float = -1.0
	var best_normal := Vector2.ZERO
	var best_side := Vector2.ZERO
	for side in _rim_side_centers(ring):
		var delta: Vector2 = ball_c - side
		var dist: float = delta.length()
		if dist >= min_dist:
			continue
		var depth: float = min_dist - dist
		if depth > best_depth:
			best_depth = depth
			best_side = side
			if dist > 0.0001:
				best_normal = delta / dist
			else:
				best_normal = Vector2(-1.0, 0.0)
	if best_depth < 0.0:
		return {}
	return {"depth": best_depth, "normal": best_normal, "side": best_side}


func _resolve_rings(prev_x: float, prev_y: float) -> void:
	var steps: int = 12
	for ring in _rings:
		var hit_t: float = -1.0
		var hit: Dictionary = {}
		for step in range(1, steps + 1):
			var t: float = float(step) / float(steps)
			var sx: float = lerpf(prev_x, _ball_world_x, t)
			var sy: float = lerpf(prev_y, _ball_screen.y, t)
			var candidate: Dictionary = _ball_hit_rim_side(ring, sx, sy)
			if not candidate.is_empty():
				hit_t = t
				hit = candidate
				_ball_world_x = sx
				_ball_screen.y = sy
				break
		if hit_t < 0.0:
			continue

		var normal: Vector2 = hit["normal"]
		var incoming := Vector2(_ball_vx, _ball_vy)
		var vn: float = incoming.dot(normal)
		if vn < 0.0:
			# Soft angle change from impact, without flipping the forward push.
			var v_n: Vector2 = normal * vn
			var v_t: Vector2 = incoming - v_n
			var reflected: Vector2 = v_t - v_n * RING_RESTITUTION
			var impact: float = -vn
			var spring: float = RING_SPRING * (0.35 + clampf(impact / 900.0, 0.0, 1.0))
			reflected += normal * spring
			var outgoing: Vector2 = incoming.lerp(reflected, RING_DEFLECT_BLEND)
			outgoing.x = maxf(outgoing.x, VX * RING_MIN_FORWARD)
			_ball_vx = outgoing.x
			_ball_vy = outgoing.y

		var push: float = hit["depth"] + RING_SEPARATION
		_ball_world_x += normal.x * push
		_ball_screen.y += normal.y * push


func _input(event: InputEvent) -> void:
	if event.is_action_pressed("tap"):
		_gravity_on = true
		if _ball_ready:
			_ball_vy = TAP_PUSH_VY


func _draw() -> void:
	var size := get_viewport_rect().size
	if size.x <= 0.0:
		return

	_draw_sky(size)
	_draw_ground(size)
	_draw_clouds(size)

	# Far half of each rim (away from viewer), then ball, then near half —
	# so the ball reads as passing through the ring's center in depth.
	for ring in _rings:
		var sx: float = _world_to_screen_x(ring["world_x"])
		if sx < -220.0 or sx > size.x + 220.0:
			continue
		_draw_ring_half(Vector2(sx, ring["center_y"]), false)

	if _ball_ready:
		_ball_screen.x = _ball_screen_x()
		_draw_ball(_ball_screen)

	for ring in _rings:
		var sx: float = _world_to_screen_x(ring["world_x"])
		if sx < -220.0 or sx > size.x + 220.0:
			continue
		_draw_ring_half(Vector2(sx, ring["center_y"]), true)


func _draw_sky(size: Vector2) -> void:
	draw_rect(Rect2(Vector2.ZERO, size), Color(0.53, 0.81, 0.98))
	draw_rect(Rect2(0.0, size.y * 0.35, size.x, size.y * 0.25), Color(0.58, 0.85, 1.0, 0.35))
	draw_rect(Rect2(0.0, size.y * 0.55, size.x, size.y * 0.2), Color(0.45, 0.72, 0.95, 0.25))


func _draw_clouds(size: Vector2) -> void:
	var cols: Array = [Color(1, 1, 1, 0.28), Color(1, 1, 1, 0.2)]
	for i in 6:
		var layer: float = float(i % 2)
		var speed: float = 0.35 + layer * 0.25
		var base_x: float = fmod(_cloud_offset * speed + float(i) * 210.0, size.x + 260.0) - 130.0
		var y: float = 90.0 + float(i) * 48.0 + layer * 22.0
		draw_circle(Vector2(base_x, y), 38.0 + layer * 10.0, cols[int(layer)])
		draw_circle(Vector2(base_x + 32.0, y + 6.0), 28.0 + layer * 8.0, cols[int(layer)])
		draw_circle(Vector2(base_x + 58.0, y - 2.0), 24.0 + layer * 8.0, cols[int(layer)])


func _draw_ground(size: Vector2) -> void:
	var top: float = size.y - GROUND_HEIGHT
	draw_rect(Rect2(0.0, top, size.x, GROUND_HEIGHT), Color(0.18, 0.49, 0.2))
	draw_rect(Rect2(0.0, top, size.x, 10.0), Color(0.29, 0.63, 0.31))
	var scroll: float = _ball_world_x if _gravity_on else 0.0
	for i in int(size.x / 80.0) + 2:
		var x: float = fmod(float(i) * 80.0 - fmod(scroll, 80.0), size.x)
		draw_line(Vector2(x, top + 14.0), Vector2(x + 26.0, top + 14.0), Color(0.1, 0.3, 0.12, 0.35), 3.0)


## near_half = closer to viewer (lower arc). far half is drawn behind the ball.
func _draw_ring_half(center: Vector2, near_half: bool) -> void:
	var r: float = RING_RADIUS
	var ry: float = r * RING_RIM_Y_SCALE
	var thick: float = RING_THICKNESS
	var xform := Transform2D(Vector2(1.0, 0.0), Vector2(RING_VIEW_SKEW, 1.0), center)
	draw_set_transform_matrix(xform)

	if near_half:
		_draw_ellipse_arc(Vector2.ZERO, r, ry, Color(0.55, 0.08, 0.08), thick + 1.5, true)
		_draw_ellipse_arc(Vector2.ZERO, r, ry, Color(0.93, 0.28, 0.22), thick, true)
		_draw_ellipse_arc(Vector2(-r * 0.12, ry * 0.08), r * 0.5, ry * 0.35, Color(1.0, 0.62, 0.45, 0.3), thick * 0.4, true)
	else:
		_draw_ellipse_arc(Vector2(6.0, 8.0), r, ry, Color(0, 0, 0, 0.22), thick + 4.0, false)
		_draw_ellipse_arc(Vector2.ZERO, r, ry, Color(1.0, 0.35, 0.32, 0.18), thick + 7.0, false)
		_draw_ellipse_arc(Vector2.ZERO, r, ry, Color(0.55, 0.08, 0.08), thick + 1.5, false)
		_draw_ellipse_arc(Vector2.ZERO, r, ry, Color(0.93, 0.28, 0.22), thick, false)

	draw_set_transform_matrix(Transform2D.IDENTITY)


## With y-down coords: sin>0 is the lower arc (near), sin<0 is the upper arc (far).
func _draw_ellipse_arc(
	offset: Vector2,
	rx: float,
	ry: float,
	color: Color,
	line_w: float,
	near_half: bool
) -> void:
	var steps: int = 40
	var points: PackedVector2Array = []
	# Near: 0 → π (bottom). Far: π → TAU (top).
	var a0: float = 0.0 if near_half else PI
	var a1: float = PI if near_half else TAU
	for i in range(steps + 1):
		var a: float = lerpf(a0, a1, float(i) / float(steps))
		points.append(offset + Vector2(cos(a) * rx, sin(a) * ry))
	draw_polyline(points, color, line_w, true)


func _draw_ball(center: Vector2) -> void:
	var r: float = BALL_RADIUS
	draw_circle(center + Vector2(10.0, r + 8.0), r * 0.85, Color(0, 0, 0, 0.15))
	draw_circle(center, r + 5.0, Color(0.9, 0.45, 0.1, 0.25))
	draw_circle(center, r, Color(0.86, 0.28, 0.05))
	draw_circle(center + Vector2(-r * 0.28, -r * 0.32), r * 0.55, Color(1.0, 0.55, 0.18, 0.65))
	draw_arc(center, r, 0.0, TAU, 48, Color(0.36, 0.14, 0.03), 3.0, true)
	draw_line(center + Vector2(-r * 0.2, 0.0), center + Vector2(r * 0.75, r * 0.05), Color(0.42, 0.18, 0.05, 0.55), 2.5)
	draw_line(center + Vector2(-r * 0.1, -r * 0.15), center + Vector2(r * 0.55, -r * 0.45), Color(0.42, 0.18, 0.05, 0.45), 2.5)
