<?php
/*
 * Lightweight JSON API for BL Mikhmon Android app.
 */
session_start();
error_reporting(0);
@set_time_limit(60);
header('Content-Type: application/json; charset=utf-8');

include_once('../include/config.php');
include_once('../include/users_manager.php');
include_once('../lib/routeros_api.class.php');
include_once('../lib/formatbytesbites.php');
include_once('../lib/mkcache.php');

// Decrypt helper from config.php / theme
if (!function_exists('decrypt')) {
    function decrypt($string, $key = 128) {
        $result = '';
        $string = base64_decode($string);
        for ($i = 0, $k = strlen($string); $i < $k; $i++) {
            $char = substr($string, $i, 1);
            $keychar = substr($key, ($i % strlen($key)) - 1, 1);
            $char = chr(ord($char) - ord($keychar));
            $result .= $char;
        }
        return $result;
    }
}

function api_out($arr, $code = 200) {
    http_response_code($code);
    echo json_encode($arr, JSON_UNESCAPED_SLASHES | JSON_UNESCAPED_UNICODE);
    exit;
}

function api_routers_for($user, $data) {
    $list = array();
    if (!function_exists('um_my_routers')) return $list;
    foreach (um_my_routers($user) as $r) {
        if (!isset($data[$r])) continue;
        $host = explode('!', $data[$r][1])[1] ?? '';
        $hname = explode('%', $data[$r][4])[1] ?? $r;
        $dns = explode('^', $data[$r][5])[1] ?? '';
        $curr = explode('&', $data[$r][6])[1] ?? 'Rp';
        $list[] = array(
            'session' => $r,
            'name' => $hname,
            'host' => $host,
            'dns' => $dns,
            'currency' => $curr,
        );
    }
    return $list;
}

function api_connect($session, $data) {
    if (!isset($data[$session])) {
        api_out(array('ok' => false, 'error' => 'Router tidak ditemukan'), 404);
    }
    $iphost = explode('!', $data[$session][1])[1] ?? '';
    $userhost = explode('@|@', $data[$session][2])[1] ?? '';
    $passwdhost = explode('#|#', $data[$session][3])[1] ?? '';

    $API = new RouterosAPI();
    $API->debug = false;
    $API->timeout = 5;
    $API->attempts = 2;
    $API->delay = 1;

    if (!$API->connect($iphost, $userhost, decrypt($passwdhost))) {
        api_out(array('ok' => false, 'error' => 'Gagal terhubung ke router MikroTik'), 502);
    }
    return $API;
}

function api_rand_str($len, $charset) {
    $out = '';
    $max = strlen($charset) - 1;
    for ($i = 0; $i < $len; $i++) {
        $out .= $charset[random_int(0, $max)];
    }
    return $out;
}

$action = $_REQUEST['action'] ?? '';

if ($action === 'login') {
    $user = trim($_POST['user'] ?? '');
    $pass = $_POST['pass'] ?? '';
    $useradm = explode('<|<', $data['mikhmon'][1] ?? '')[1] ?? '';
    $passadm = explode('>|>', $data['mikhmon'][2] ?? '')[1] ?? '';

    $ok = false;
    if ($user !== '' && $pass !== '') {
        if (function_exists('um_auth') && um_auth($user, $pass)) {
            $ok = true;
        } elseif ($user === $useradm && $pass === decrypt($passadm)) {
            $ok = true;
            if (function_exists('um_add_user') && !um_get($user)) {
                um_add_user($user, $pass, 'admin');
            }
        }
    }
    if (!$ok) {
        if (function_exists('wl_log')) wl_log('login_gagal', 'android username: ' . $user, $user);
        session_write_close();
        api_out(array('ok' => false, 'error' => 'Username atau password salah'), 401);
    }

    $_SESSION['mikhmon'] = $user;
    um_ensure_session_user();
    $expired = function_exists('um_is_expired') && um_is_expired($user);
    $exp_date = function_exists('um_get_expiry') ? um_get_expiry($user) : '';
    if (function_exists('wl_log')) {
        wl_log('login', $expired ? 'android (masa berlaku habis)' : 'android berhasil', $user);
    }
    session_write_close();

    api_out(array(
        'ok' => true,
        'user' => $user,
        'role' => um_role($user),
        'expired' => $expired,
        'expires_at' => $exp_date,
        'routers' => $expired ? array() : api_routers_for($user, $data),
    ));
}

if ($action === 'logout') {
    $u = $_SESSION['mikhmon'] ?? '-';
    if (function_exists('wl_log')) wl_log('logout', 'android keluar', $u);
    session_destroy();
    api_out(array('ok' => true));
}

if (!isset($_SESSION['mikhmon']) || $_SESSION['mikhmon'] === '') {
    session_write_close();
    api_out(array('ok' => false, 'error' => 'Sesi habis, silakan login ulang'), 401);
}

$user = $_SESSION['mikhmon'];
session_write_close();

$expired = function_exists('um_is_expired') && um_is_expired($user);
$exp_date = function_exists('um_get_expiry') ? um_get_expiry($user) : '';

if ($action === 'me') {
    api_out(array(
        'ok' => true,
        'user' => $user,
        'role' => um_role($user),
        'expired' => $expired,
        'expires_at' => $exp_date,
        'routers' => $expired ? array() : api_routers_for($user, $data),
    ));
}

if ($expired) {
    api_out(array(
        'ok' => false,
        'expired' => true,
        'expires_at' => $exp_date,
        'error' => 'Masa berlaku akun Anda telah habis. Silakan hubungi Admin.',
    ), 403);
}

if ($action === 'routers') {
    api_out(array('ok' => true, 'routers' => api_routers_for($user, $data)));
}

if ($action === 'change_password') {
    $oldp = $_POST['old_pass'] ?? '';
    $newp = $_POST['new_pass'] ?? '';
    if ($newp === '' || !um_auth($user, $oldp)) {
        api_out(array('ok' => false, 'error' => 'Password lama salah atau password baru kosong'), 400);
    }
    um_change_password($user, $newp);
    if (function_exists('wl_log')) wl_log('ganti_password', 'android berhasil', $user);
    api_out(array('ok' => true));
}

if ($action === 'admin_users') {
    if (!um_is_admin($user)) api_out(array('ok' => false, 'error' => 'Khusus Admin'), 403);
    $all = um_load();
    $out = array();
    foreach ($all as $uname => $info) {
        $out[] = array(
            'username' => $uname,
            'role' => um_role($uname),
            'expires_at' => um_get_expiry($uname),
            'expired' => um_is_expired($uname),
            'routers' => $info['routers'] ?? array(),
        );
    }
    $avail = array();
    foreach ($data as $k => $v) {
        if ($k !== 'mikhmon' && strpos($k, 'new-') !== 0) $avail[] = $k;
    }
    api_out(array('ok' => true, 'users' => $out, 'available_routers' => $avail));
}

if ($action === 'admin_user_save') {
    if (!um_is_admin($user)) api_out(array('ok' => false, 'error' => 'Khusus Admin'), 403);
    $op = $_POST['op'] ?? '';
    $target = trim($_POST['username'] ?? '');
    if ($target === '') api_out(array('ok' => false, 'error' => 'Username wajib diisi'), 400);

    if ($op === 'delete') {
        if (!um_delete_user($target)) api_out(array('ok' => false, 'error' => 'User tidak dapat dihapus'), 400);
        if (function_exists('wl_log')) wl_log('hapus_user', 'android ' . $target, $user);
        api_out(array('ok' => true));
    } elseif ($op === 'add') {
        $pw = $_POST['password'] ?? '';
        $rl = ($_POST['role'] ?? 'user') === 'admin' ? 'admin' : 'user';
        $exp = trim($_POST['expires_at'] ?? '');
        $rlist = array_filter(array_map('trim', explode(',', $_POST['routers'] ?? '')));
        if ($pw === '' || !um_add_user($target, $pw, $rl)) {
            api_out(array('ok' => false, 'error' => 'Gagal menambah user (sudah ada atau password kosong)'), 400);
        }
        if ($rl === 'user') {
            um_set_routers($target, $rlist);
            if ($exp !== '') um_set_expiry($target, $exp);
        }
        if (function_exists('wl_log')) wl_log('tambah_user', 'android ' . $target . ' (' . $rl . ')', $user);
        api_out(array('ok' => true));
    } elseif ($op === 'edit') {
        $pw = $_POST['password'] ?? '';
        $exp = trim($_POST['expires_at'] ?? '');
        $rlist = array_filter(array_map('trim', explode(',', $_POST['routers'] ?? '')));
        if (um_get($target) === null) api_out(array('ok' => false, 'error' => 'User tidak ditemukan'), 404);
        if ($pw !== '') um_change_password($target, $pw);
        if (!um_is_admin($target)) {
            if (!empty($rlist)) um_set_routers($target, $rlist);
            um_set_expiry($target, $exp);
        }
        if (function_exists('wl_log')) wl_log('ubah_user', 'android ' . $target . ($exp !== '' ? ' exp=' . $exp : ''), $user);
        api_out(array('ok' => true));
    }
    api_out(array('ok' => false, 'error' => 'Operasi tidak valid'), 400);
}

if ($action === 'weblog') {
    if (!um_is_admin($user)) api_out(array('ok' => false, 'error' => 'Khusus Admin'), 403);
    $rows = function_exists('wl_read') ? wl_read(100) : array();
    api_out(array('ok' => true, 'logs' => $rows));
}

$session = $_REQUEST['session'] ?? '';
if ($session === '' || !um_owns($user, $session)) {
    api_out(array('ok' => false, 'error' => 'Akses router ditolak'), 403);
}

if ($action === 'router_status') {
    $host = explode('!', $data[$session][1] ?? '')[1] ?? '';
    $online = false;
    if ($host !== '') {
        $parts = explode(':', $host);
        $ip = trim($parts[0]);
        $port = (isset($parts[1]) && is_numeric($parts[1])) ? (int)$parts[1] : 8728;
        if ($ip !== '') {
            $fp = @fsockopen($ip, $port, $errno, $errstr, 2.0);
            if ($fp) {
                fclose($fp);
                $online = true;
            }
        }
    }
    api_out(array('ok' => true, 'online' => $online));
}

$API = api_connect($session, $data);

if ($action === 'dashboard') {
    $identity = $API->comm('/system/identity/print')[0]['name'] ?? $session;
    $clock = $API->comm('/system/clock/print')[0] ?? array();
    $res = $API->comm('/system/resource/print')[0] ?? array();
    $rb = $API->comm('/system/routerboard/print')[0] ?? array();
    $users_count = (int)$API->comm('/ip/hotspot/user/print', array('count-only' => ''));
    $active_count = (int)$API->comm('/ip/hotspot/active/print', array('count-only' => ''));

    $tz = $clock['time-zone-name'] ?? 'Asia/Jakarta';
    if ($tz !== '') @date_default_timezone_set($tz);

    $livereport = explode('@!@', $data[$session][11] ?? '')[1] ?? '';
    $currency = explode('&', $data[$session][6] ?? '')[1] ?? 'Rp';
    $today_vcr = 0;
    $today_inc = 0;
    $month_vcr = 0;
    $month_inc = 0;

    if ($livereport !== 'disable') {
        $thisD = str_pad(date('d'), 2, '0', STR_PAD_LEFT);
        $thisM = strtolower(date('M'));
        $thisY = date('Y');
        $idhr = $thisM . '/' . $thisD . '/' . $thisY;
        $idbl = $thisM . $thisY;
        $sales = mk_sales_cached($API, $session, $idbl, 120);
        foreach ($sales as $row) {
            $parts = explode('-|-', $row['name'] ?? '');
            $price = (float)($parts[3] ?? 0);
            $month_vcr++;
            $month_inc += $price;
            if (($parts[0] ?? '') === $idhr) {
                $today_vcr++;
                $today_inc += $price;
            }
        }
    }
    $API->disconnect();

    api_out(array(
        'ok' => true,
        'identity' => $identity,
        'date' => $clock['date'] ?? '',
        'time' => $clock['time'] ?? '',
        'uptime' => isset($res['uptime']) ? formatDTM($res['uptime']) : '-',
        'board' => $res['board-name'] ?? '-',
        'model' => $rb['model'] ?? '-',
        'version' => $res['version'] ?? '-',
        'cpu_load' => (int)($res['cpu-load'] ?? 0),
        'free_memory' => isset($res['free-memory']) ? formatBytes($res['free-memory'], 2) : '-',
        'free_hdd' => isset($res['free-hdd-space']) ? formatBytes($res['free-hdd-space'], 2) : '-',
        'users_count' => $users_count,
        'active_count' => $active_count,
        'currency' => $currency,
        'today_vcr' => $today_vcr,
        'today_income' => $today_inc,
        'month_vcr' => $month_vcr,
        'month_income' => $month_inc,
    ));
}

if ($action === 'profiles') {
    $rows = $API->comm('/ip/hotspot/user/profile/print');
    $API->disconnect();
    $out = array();
    if (is_array($rows)) {
        foreach ($rows as $r) {
            $onlogin = $r['on-login'] ?? '';
            $price = '';
            $validity = '';
            if (strpos($onlogin, ':put (",') !== false) {
                $parts = explode(',', $onlogin);
                $price = trim($parts[2] ?? '');
                $validity = trim($parts[3] ?? '');
            }
            $out[] = array(
                'name' => $r['name'] ?? '',
                'rate_limit' => $r['rate-limit'] ?? '',
                'shared_users' => $r['shared-users'] ?? '1',
                'price' => $price,
                'validity' => $validity,
            );
        }
    }
    api_out(array('ok' => true, 'profiles' => $out));
}

if ($action === 'users') {
    $prof = $_REQUEST['profile'] ?? '';
    $query = ($prof !== '' && $prof !== 'all') ? array('?profile' => $prof) : array();
    $rows = $API->comm('/ip/hotspot/user/print', $query);
    $API->disconnect();
    $out = array();
    if (is_array($rows)) {
        foreach ($rows as $r) {
            $out[] = array(
                'id' => $r['.id'] ?? '',
                'name' => $r['name'] ?? '',
                'password' => $r['password'] ?? '',
                'profile' => $r['profile'] ?? '',
                'uptime' => isset($r['uptime']) ? formatDTM($r['uptime']) : '0s',
                'limit_uptime' => $r['limit-uptime'] ?? '',
                'bytes_in' => formatBytes((float)($r['bytes-in'] ?? 0), 1),
                'bytes_out' => formatBytes((float)($r['bytes-out'] ?? 0), 1),
                'comment' => $r['comment'] ?? '',
                'disabled' => (($r['disabled'] ?? 'false') === 'true'),
            );
        }
    }
    api_out(array('ok' => true, 'users' => $out));
}

if ($action === 'active') {
    $rows = $API->comm('/ip/hotspot/active/print');
    $API->disconnect();
    $out = array();
    if (is_array($rows)) {
        foreach ($rows as $r) {
            $out[] = array(
                'id' => $r['.id'] ?? '',
                'user' => $r['user'] ?? '',
                'address' => $r['address'] ?? '',
                'mac' => $r['mac-address'] ?? '',
                'uptime' => isset($r['uptime']) ? formatDTM($r['uptime']) : '0s',
                'bytes_in' => formatBytes((float)($r['bytes-in'] ?? 0), 1),
                'bytes_out' => formatBytes((float)($r['bytes-out'] ?? 0), 1),
                'server' => $r['server'] ?? '',
            );
        }
    }
    api_out(array('ok' => true, 'active' => $out));
}

if ($action === 'add_user') {
    $name = trim($_POST['name'] ?? '');
    $pass = $_POST['password'] ?? '';
    $profile = trim($_POST['profile'] ?? 'default');
    $timelimit = trim($_POST['timelimit'] ?? '');
    $comment = trim($_POST['comment'] ?? '');
    if ($name === '') {
        $API->disconnect();
        api_out(array('ok' => false, 'error' => 'Username wajib diisi'), 400);
    }
    $params = array(
        'name' => $name,
        'password' => $pass,
        'profile' => $profile,
    );
    if ($timelimit !== '') $params['limit-uptime'] = $timelimit;
    if ($comment !== '') $params['comment'] = $comment;
    $res = $API->comm('/ip/hotspot/user/add', $params);
    $API->disconnect();
    if (isset($res['!trap'])) {
        api_out(array('ok' => false, 'error' => $res['!trap'][0]['message'] ?? 'Gagal menambah user'), 400);
    }
    api_out(array('ok' => true, 'name' => $name, 'password' => $pass, 'profile' => $profile));
}

if ($action === 'generate_vouchers') {
    $qty = max(1, min(100, (int)($_POST['qty'] ?? 1)));
    $mode = ($_POST['mode'] ?? 'vc') === 'up' ? 'up' : 'vc';
    $userl = max(3, min(10, (int)($_POST['userl'] ?? 6)));
    $prefix = trim($_POST['prefix'] ?? '');
    $char = $_POST['char'] ?? 'mix';
    $profile = trim($_POST['profile'] ?? 'default');
    $timelimit = trim($_POST['timelimit'] ?? '');
    $comment = trim($_POST['comment'] ?? '');

    $lower = 'abcdefghijkmnopqrstuvwxyz';
    $upper = 'ABCDEFGHJKLMNPQRSTUVWXYZ';
    $nums = '23456789';
    $charset = $lower . $nums;
    if ($char === 'num') $charset = '0123456789';
    elseif ($char === 'lower') $charset = $lower;
    elseif ($char === 'upper') $charset = $upper;
    elseif ($char === 'upplow') $charset = $lower . $upper;
    elseif ($char === 'mix1') $charset = $upper . $nums;
    elseif ($char === 'mix2') $charset = $lower . $upper . $nums;

    $commt = $mode . '-' . rand(100, 999) . '-' . date('m.d.y') . ($comment !== '' ? '-' . $comment : '');
    $created = array();

    for ($i = 0; $i < $qty; $i++) {
        $u = $prefix . api_rand_str($userl, $charset);
        $p = ($mode === 'vc') ? $u : api_rand_str($userl, $charset);
        $params = array(
            'name' => $u,
            'password' => $p,
            'profile' => $profile,
            'comment' => $commt,
        );
        if ($timelimit !== '') $params['limit-uptime'] = $timelimit;
        $res = $API->comm('/ip/hotspot/user/add', $params);
        if (!isset($res['!trap'])) {
            $created[] = array('user' => $u, 'password' => $p, 'profile' => $profile);
        }
    }
    $API->disconnect();

    api_out(array('ok' => true, 'count' => count($created), 'comment' => $commt, 'vouchers' => $created));
}

if ($action === 'edit_user') {
    $id = trim($_POST['id'] ?? '');
    $name = trim($_POST['name'] ?? '');
    $pass = $_POST['password'] ?? '';
    $profile = trim($_POST['profile'] ?? '');
    $timelimit = trim($_POST['timelimit'] ?? '');
    $comment = trim($_POST['comment'] ?? '');
    if ($id === '' || $name === '') {
        $API->disconnect();
        api_out(array('ok' => false, 'error' => 'ID dan username wajib diisi'), 400);
    }
    $params = array('.id' => $id, 'name' => $name, 'password' => $pass);
    if ($profile !== '') $params['profile'] = $profile;
    if ($timelimit !== '') $params['limit-uptime'] = $timelimit;
    if ($comment !== '') $params['comment'] = $comment;
    $res = $API->comm('/ip/hotspot/user/set', $params);
    $API->disconnect();
    if (isset($res['!trap'])) api_out(array('ok' => false, 'error' => $res['!trap'][0]['message'] ?? 'Gagal mengubah user'), 400);
    api_out(array('ok' => true));
}

if ($action === 'scheduler') {
    $rows = $API->comm('/system/scheduler/print');
    $API->disconnect();
    $out = array();
    if (is_array($rows)) {
        foreach ($rows as $r) {
            $out[] = array(
                'id' => $r['.id'] ?? '',
                'name' => $r['name'] ?? '',
                'interval' => $r['interval'] ?? '',
                'next_run' => $r['next-run'] ?? '',
                'disabled' => (($r['disabled'] ?? 'false') === 'true'),
            );
        }
    }
    api_out(array('ok' => true, 'scheduler' => $out));
}

if ($action === 'user_action') {
    $op = $_POST['op'] ?? '';
    $id = $_POST['id'] ?? '';
    if ($id === '') {
        $API->disconnect();
        api_out(array('ok' => false, 'error' => 'ID tidak valid'), 400);
    }
    if ($op === 'enable') {
        $API->comm('/ip/hotspot/user/enable', array('.id' => $id));
    } elseif ($op === 'disable') {
        $API->comm('/ip/hotspot/user/disable', array('.id' => $id));
    } elseif ($op === 'remove') {
        $API->comm('/ip/hotspot/user/remove', array('.id' => $id));
    } elseif ($op === 'kick_active') {
        $API->comm('/ip/hotspot/active/remove', array('.id' => $id));
    } elseif ($op === 'remove_host') {
        $API->comm('/ip/hotspot/host/remove', array('.id' => $id));
    } elseif ($op === 'remove_cookie') {
        $API->comm('/ip/hotspot/cookie/remove', array('.id' => $id));
    } elseif ($op === 'enable_binding') {
        $API->comm('/ip/hotspot/ip-binding/enable', array('.id' => $id));
    } elseif ($op === 'disable_binding') {
        $API->comm('/ip/hotspot/ip-binding/disable', array('.id' => $id));
    } elseif ($op === 'remove_binding') {
        $API->comm('/ip/hotspot/ip-binding/remove', array('.id' => $id));
    } elseif ($op === 'remove_profile') {
        $API->comm('/ip/hotspot/user/profile/remove', array('.id' => $id));
    } elseif ($op === 'reset_user') {
        $API->comm('/ip/hotspot/user/reset-counters', array('.id' => $id));
    } elseif ($op === 'enable_scheduler') {
        $API->comm('/system/scheduler/enable', array('.id' => $id));
    } elseif ($op === 'disable_scheduler') {
        $API->comm('/system/scheduler/disable', array('.id' => $id));
    } elseif ($op === 'remove_scheduler') {
        $API->comm('/system/scheduler/remove', array('.id' => $id));
    } elseif ($op === 'enable_pppsecret') {
        $API->comm('/ppp/secret/enable', array('.id' => $id));
    } elseif ($op === 'disable_pppsecret') {
        $API->comm('/ppp/secret/disable', array('.id' => $id));
    } elseif ($op === 'remove_pppsecret') {
        $API->comm('/ppp/secret/remove', array('.id' => $id));
    } elseif ($op === 'remove_pprofile') {
        $API->comm('/ppp/profile/remove', array('.id' => $id));
    } elseif ($op === 'kick_pactive') {
        $API->comm('/ppp/active/remove', array('.id' => $id));
    } else {
        $API->disconnect();
        api_out(array('ok' => false, 'error' => 'Operasi tidak dikenal'), 400);
    }
    $API->disconnect();
    api_out(array('ok' => true));
}

if ($action === 'profiles_full') {
    $rows = $API->comm('/ip/hotspot/user/profile/print');
    $API->disconnect();
    $out = array();
    if (is_array($rows)) {
        foreach ($rows as $r) {
            $onlogin = $r['on-login'] ?? '';
            $price = '';
            $validity = '';
            if (strpos($onlogin, ':put (",') !== false) {
                $parts = explode(',', $onlogin);
                $price = trim($parts[2] ?? '');
                $validity = trim($parts[3] ?? '');
            }
            $out[] = array(
                'id' => $r['.id'] ?? '',
                'name' => $r['name'] ?? '',
                'rate_limit' => $r['rate-limit'] ?? '',
                'shared_users' => $r['shared-users'] ?? '1',
                'price' => $price,
                'validity' => $validity,
            );
        }
    }
    api_out(array('ok' => true, 'profiles' => $out));
}

if ($action === 'add_profile') {
    $name = trim($_POST['name'] ?? '');
    $shared = trim($_POST['shared_users'] ?? '1');
    $rate = trim($_POST['rate_limit'] ?? '');
    if ($name === '') {
        $API->disconnect();
        api_out(array('ok' => false, 'error' => 'Nama profile wajib diisi'), 400);
    }
    $params = array('name' => $name, 'shared-users' => $shared);
    if ($rate !== '') $params['rate-limit'] = $rate;
    $res = $API->comm('/ip/hotspot/user/profile/add', $params);
    $API->disconnect();
    if (isset($res['!trap'])) api_out(array('ok' => false, 'error' => $res['!trap'][0]['message'] ?? 'Gagal menambah profile'), 400);
    api_out(array('ok' => true));
}

if ($action === 'hosts') {
    $rows = $API->comm('/ip/hotspot/host/print');
    $API->disconnect();
    $out = array();
    if (is_array($rows)) {
        foreach ($rows as $r) {
            $out[] = array(
                'id' => $r['.id'] ?? '',
                'mac' => $r['mac-address'] ?? '',
                'address' => $r['address'] ?? '',
                'to_address' => $r['to-address'] ?? '',
                'server' => $r['server'] ?? '',
                'authorized' => (($r['authorized'] ?? 'false') === 'true'),
                'bypassed' => (($r['bypassed'] ?? 'false') === 'true'),
                'comment' => $r['comment'] ?? '',
            );
        }
    }
    api_out(array('ok' => true, 'hosts' => $out));
}

if ($action === 'cookies') {
    $rows = $API->comm('/ip/hotspot/cookie/print');
    $API->disconnect();
    $out = array();
    if (is_array($rows)) {
        foreach ($rows as $r) {
            $out[] = array(
                'id' => $r['.id'] ?? '',
                'user' => $r['user'] ?? '',
                'mac' => $r['mac-address'] ?? '',
                'expires_in' => $r['expires-in'] ?? '',
            );
        }
    }
    api_out(array('ok' => true, 'cookies' => $out));
}

if ($action === 'bindings') {
    $rows = $API->comm('/ip/hotspot/ip-binding/print');
    $API->disconnect();
    $out = array();
    if (is_array($rows)) {
        foreach ($rows as $r) {
            $out[] = array(
                'id' => $r['.id'] ?? '',
                'mac' => $r['mac-address'] ?? '',
                'address' => $r['address'] ?? '',
                'to_address' => $r['to-address'] ?? '',
                'type' => $r['type'] ?? 'regular',
                'comment' => $r['comment'] ?? '',
                'disabled' => (($r['disabled'] ?? 'false') === 'true'),
            );
        }
    }
    api_out(array('ok' => true, 'bindings' => $out));
}

if ($action === 'add_binding') {
    $mac = trim($_POST['mac'] ?? '');
    $addr = trim($_POST['address'] ?? '');
    $type = trim($_POST['type'] ?? 'bypassed');
    $comment = trim($_POST['comment'] ?? '');
    $params = array('type' => $type);
    if ($mac !== '') $params['mac-address'] = $mac;
    if ($addr !== '') $params['address'] = $addr;
    if ($comment !== '') $params['comment'] = $comment;
    $res = $API->comm('/ip/hotspot/ip-binding/add', $params);
    $API->disconnect();
    if (isset($res['!trap'])) api_out(array('ok' => false, 'error' => $res['!trap'][0]['message'] ?? 'Gagal menambah IP binding'), 400);
    api_out(array('ok' => true));
}

if ($action === 'logs') {
    $rows = $API->comm('/log/print', array('?topics' => 'hotspot,info,debug'));
    $API->disconnect();
    $out = array();
    if (is_array($rows)) {
        foreach (array_slice(array_reverse($rows), 0, 80) as $r) {
            $out[] = array(
                'time' => $r['time'] ?? '',
                'topics' => $r['topics'] ?? '',
                'message' => $r['message'] ?? '',
            );
        }
    }
    api_out(array('ok' => true, 'logs' => $out));
}

if ($action === 'dhcp_leases') {
    $rows = $API->comm('/ip/dhcp-server/lease/print');
    $API->disconnect();
    $out = array();
    if (is_array($rows)) {
        foreach ($rows as $r) {
            $out[] = array(
                'address' => $r['address'] ?? '',
                'mac' => $r['mac-address'] ?? '',
                'host_name' => $r['host-name'] ?? '',
                'status' => $r['status'] ?? '',
                'server' => $r['server'] ?? '',
            );
        }
    }
    api_out(array('ok' => true, 'leases' => $out));
}

if ($action === 'traffic') {
    $iface = trim($_REQUEST['iface'] ?? '');
    $ifaces = $API->comm('/interface/print');
    $names = array();
    if (is_array($ifaces)) {
        foreach ($ifaces as $if) {
            if (!empty($if['name'])) $names[] = $if['name'];
        }
    }
    if ($iface === '' && !empty($names)) $iface = $names[0];
    $tx = '0 bps';
    $rx = '0 bps';
    if ($iface !== '') {
        $mon = $API->comm('/interface/monitor-traffic', array('interface' => $iface, 'once' => ''));
        $tx = formatBites((float)($mon[0]['tx-bits-per-second'] ?? 0), 2);
        $rx = formatBites((float)($mon[0]['rx-bits-per-second'] ?? 0), 2);
    }
    $API->disconnect();
    api_out(array('ok' => true, 'iface' => $iface, 'interfaces' => $names, 'tx' => $tx, 'rx' => $rx));
}

if ($action === 'selling_report') {
    $period = $_REQUEST['period'] ?? 'today';
    $clock = $API->comm('/system/clock/print')[0] ?? array();
    $tz = $clock['time-zone-name'] ?? 'Asia/Jakarta';
    if ($tz !== '') @date_default_timezone_set($tz);
    $thisD = str_pad(date('d'), 2, '0', STR_PAD_LEFT);
    $thisM = strtolower(date('M'));
    $thisY = date('Y');
    $idhr = $thisM . '/' . $thisD . '/' . $thisY;
    $idbl = $thisM . $thisY;
    $sales = mk_sales_cached($API, $session, $idbl, 60);
    $API->disconnect();

    $curr = explode('&', $data[$session][6] ?? '')[1] ?? 'Rp';
    $items = array();
    $total = 0;
    foreach (array_reverse($sales) as $row) {
        $p = explode('-|-', $row['name'] ?? '');
        $d = $p[0] ?? '';
        if ($period === 'today' && $d !== $idhr) continue;
        $price = (float)($p[3] ?? 0);
        $total += $price;
        $items[] = array(
            'date' => $d,
            'time' => $p[1] ?? '',
            'user' => $p[2] ?? '',
            'price' => $price,
            'profile' => $p[7] ?? '',
        );
        if (count($items) >= 200) break;
    }
    api_out(array('ok' => true, 'currency' => $curr, 'count' => count($items), 'total' => $total, 'items' => $items));
}

if ($action === 'system_power') {
    $op = $_POST['op'] ?? '';
    if ($op === 'reboot') {
        $API->comm('/system/reboot');
        $API->disconnect();
        api_out(array('ok' => true));
    } elseif ($op === 'shutdown') {
        $API->comm('/system/shutdown');
        $API->disconnect();
        api_out(array('ok' => true));
    }
    $API->disconnect();
    api_out(array('ok' => false, 'error' => 'Operasi tidak valid'), 400);
}

if ($action === 'ppp_secrets') {
    $rows = $API->comm('/ppp/secret/print');
    $API->disconnect();
    $out = array();
    if (is_array($rows)) {
        foreach ($rows as $r) {
            $out[] = array(
                'id' => $r['.id'] ?? '',
                'name' => $r['name'] ?? '',
                'password' => $r['password'] ?? '',
                'service' => $r['service'] ?? 'any',
                'profile' => $r['profile'] ?? '',
                'local_address' => $r['local-address'] ?? '',
                'remote_address' => $r['remote-address'] ?? '',
                'disabled' => (($r['disabled'] ?? 'false') === 'true'),
            );
        }
    }
    api_out(array('ok' => true, 'secrets' => $out));
}

if ($action === 'add_pppsecret') {
    $name = trim($_POST['name'] ?? '');
    $pass = $_POST['password'] ?? '';
    $service = trim($_POST['service'] ?? 'pppoe');
    $profile = trim($_POST['profile'] ?? 'default');
    if ($name === '') { $API->disconnect(); api_out(array('ok' => false, 'error' => 'Nama wajib diisi'), 400); }
    $res = $API->comm('/ppp/secret/add', array('name' => $name, 'password' => $pass, 'service' => $service, 'profile' => $profile));
    $API->disconnect();
    if (isset($res['!trap'])) api_out(array('ok' => false, 'error' => $res['!trap'][0]['message'] ?? 'Gagal menambah PPP secret'), 400);
    api_out(array('ok' => true));
}

if ($action === 'ppp_profiles') {
    $rows = $API->comm('/ppp/profile/print');
    $API->disconnect();
    $out = array();
    if (is_array($rows)) {
        foreach ($rows as $r) {
            $out[] = array(
                'id' => $r['.id'] ?? '',
                'name' => $r['name'] ?? '',
                'local_address' => $r['local-address'] ?? '',
                'remote_address' => $r['remote-address'] ?? '',
                'rate_limit' => $r['rate-limit'] ?? '',
            );
        }
    }
    api_out(array('ok' => true, 'profiles' => $out));
}

if ($action === 'add_pppprofile') {
    $name = trim($_POST['name'] ?? '');
    $local = trim($_POST['local_address'] ?? '');
    $remote = trim($_POST['remote_address'] ?? '');
    $rate = trim($_POST['rate_limit'] ?? '');
    if ($name === '') { $API->disconnect(); api_out(array('ok' => false, 'error' => 'Nama wajib diisi'), 400); }
    $p = array('name' => $name);
    if ($local !== '') $p['local-address'] = $local;
    if ($remote !== '') $p['remote-address'] = $remote;
    if ($rate !== '') $p['rate-limit'] = $rate;
    $res = $API->comm('/ppp/profile/add', $p);
    $API->disconnect();
    if (isset($res['!trap'])) api_out(array('ok' => false, 'error' => $res['!trap'][0]['message'] ?? 'Gagal menambah PPP profile'), 400);
    api_out(array('ok' => true));
}

if ($action === 'ppp_active') {
    $rows = $API->comm('/ppp/active/print');
    $API->disconnect();
    $out = array();
    if (is_array($rows)) {
        foreach ($rows as $r) {
            $out[] = array(
                'id' => $r['.id'] ?? '',
                'name' => $r['name'] ?? '',
                'service' => $r['service'] ?? '',
                'address' => $r['address'] ?? '',
                'caller_id' => $r['caller-id'] ?? '',
                'uptime' => isset($r['uptime']) ? formatDTM($r['uptime']) : '0s',
            );
        }
    }
    api_out(array('ok' => true, 'active' => $out));
}

if ($action === 'remove_users_by_comment') {
    $comment = trim($_POST['comment'] ?? '');
    if ($comment === '') { $API->disconnect(); api_out(array('ok' => false, 'error' => 'Komentar wajib diisi'), 400); }
    $rows = $API->comm('/ip/hotspot/user/print', array('?comment' => $comment));
    $cnt = 0;
    if (is_array($rows)) {
        foreach ($rows as $r) {
            if (!empty($r['.id'])) {
                $API->comm('/ip/hotspot/user/remove', array('.id' => $r['.id']));
                $cnt++;
            }
        }
    }
    $API->disconnect();
    api_out(array('ok' => true, 'removed' => $cnt));
}

if ($action === 'remove_expired_users') {
    $rows = $API->comm('/ip/hotspot/user/print', array('?limit-uptime' => '1s'));
    $cnt = 0;
    if (is_array($rows)) {
        foreach ($rows as $r) {
            if (!empty($r['.id'])) {
                $API->comm('/ip/hotspot/user/remove', array('.id' => $r['.id']));
                $cnt++;
            }
        }
    }
    $API->disconnect();
    api_out(array('ok' => true, 'removed' => $cnt));
}

$API->disconnect();
api_out(array('ok' => false, 'error' => 'Action tidak valid'), 400);
