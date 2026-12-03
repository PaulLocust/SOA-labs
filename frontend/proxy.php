<?php
declare(strict_types=1);

function errorXml(int $status, string $reason, string $message, string $path): never
{
    http_response_code($status);
    header('Content-Type: application/xml; charset=UTF-8');
    $escape = fn(string $text): string => htmlspecialchars($text, ENT_XML1 | ENT_QUOTES, 'UTF-8');
    echo '<?xml version="1.0" encoding="UTF-8"?><error><timestamp>' . gmdate('Y-m-d\TH:i:s\Z')
        . "</timestamp><status>$status</status><error>" . $escape($reason)
        . '</error><message>' . $escape($message) . '</message><path>'
        . $escape($path) . '</path></error>';
    exit;
}

[$uri, $query] = array_pad(explode('?', $_SERVER['REQUEST_URI'], 2), 2, null);
$path = preg_replace('~^/[^/]+/soa-lab(?=/)~', '', $uri);
if (preg_match('~^/api/flats(?:/[A-Za-z0-9_+.%\~-]+)*/?$~D', $path)) {
    $service = 'flats';
} elseif (preg_match('~^/agency(?:/[A-Za-z0-9_+.%\~-]+)+/?$~D', $path)) {
    $service = 'agency';
} else {
    errorXml(404, 'Not Found', 'Unknown API route', $path);
}
if (preg_match('~(?:^|/)\.{1,2}(?:/|$)|%(?:2e|2f|5c)~i', $path)) {
    errorXml(400, 'Bad Request', 'Malformed API path', $path);
}

$method = $_SERVER['REQUEST_METHOD'];
$override = $_SERVER['HTTP_X_HTTP_METHOD_OVERRIDE'] ?? '';
if ($method === 'POST' && in_array($override, ['PUT', 'PATCH', 'DELETE'], true)) {
    $method = $override;
}
if (!in_array($method, ['GET', 'POST', 'PUT', 'PATCH', 'DELETE', 'OPTIONS'], true)) {
    errorXml(405, 'Method Not Allowed', 'Unsupported HTTP method', $path);
}

$ports = require __DIR__ . '/ports.php';
$target = 'https://127.0.0.1:' . $ports[$service] . $path . ($query === null ? '' : '?' . $query);
$context = stream_context_create([
    'http' => [
        'method' => $method,
        'header' => "Accept: application/xml\r\nContent-Length: 0",
        'ignore_errors' => true,
        'follow_location' => 0,
        'timeout' => 8,
    ],
    'ssl' => [
        'cafile' => __DIR__ . '/server.crt',
        'verify_peer' => true,
        'verify_peer_name' => true,
    ],
]);

$body = @file_get_contents($target, false, $context);
if ($body === false || !preg_match('~^HTTP/\S+ (\d{3})~', $http_response_header[0] ?? '', $status)) {
    errorXml(502, 'Bad Gateway', 'Сервис временно недоступен', $path);
}

http_response_code((int) $status[1]);
foreach ($http_response_header as $header) {
    if (preg_match('~^(Content-Type|Allow|X-Node-ID|X-Upstream):~i', $header)) {
        header($header);
    } elseif (preg_match('~^Location:\s*(?:https?://[^/]+)?(/api/flats/\d+)$~i', $header, $location)) {
        header('Location: ' . dirname($uri) . '/flats/' . basename($location[1]), true, (int) $status[1]);
    }
}
echo $body;
