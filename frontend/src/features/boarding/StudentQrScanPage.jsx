import { Html5Qrcode } from 'html5-qrcode';
import { useCallback, useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { getApiErrorMessage } from '../../api/client';
import { boardingApi } from './boardingApi';

const READER_ELEMENT_ID = 'student-qr-reader';

export default function StudentQrScanPage() {
  const [cameraActive, setCameraActive] = useState(false);
  const [cameraError, setCameraError] = useState('');
  const [qrPayload, setQrPayload] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [confirmation, setConfirmation] = useState(null);

  const processingRef = useRef(false);

  const submitQrPayload = useCallback(async (rawPayload) => {
    const cleaned = rawPayload.trim();
    if (!cleaned) return;
    setError('');
    setConfirmation(null);
    setSubmitting(true);
    try {
      const res = await boardingApi.scanQr(cleaned);
      setConfirmation(res);
      setQrPayload('');
    } catch (err) {
      setError(getApiErrorMessage(err, 'QR boarding failed.'));
    } finally {
      setSubmitting(false);
    }
  }, []);

  useEffect(() => {
    if (!cameraActive) {
      return undefined;
    }

    let cancelled = false;
    let started = false;
    const scanner = new Html5Qrcode(READER_ELEMENT_ID);

    const stopAndClear = () => {
      if (scanner.isScanning) {
        scanner
          .stop()
          .then(() => {
            try {
              scanner.clear();
            } catch {
              // Ignore cleanup errors after unmount
            }
          })
          .catch(() => {});
      } else {
        try {
          scanner.clear();
        } catch {
          // Ignore cleanup errors
        }
      }
    };

    const config = { fps: 10, qrbox: { width: 240, height: 240 } };
    const onDecodeSuccess = (decodedText) => {
      if (cancelled || processingRef.current) return;
      processingRef.current = true;
      setCameraActive(false);
      submitQrPayload(decodedText);
    };

    const bootScanner = async () => {
      try {
        await scanner.start({ facingMode: 'environment' }, config, onDecodeSuccess, () => {});
        started = true;
      } catch {
        const cameras = await Html5Qrcode.getCameras();
        if (!cameras || cameras.length === 0) {
          throw new Error('No camera found on this device.');
        }
        await scanner.start(cameras[0].id, config, onDecodeSuccess, () => {});
        started = true;
      }

      if (cancelled && started) {
        stopAndClear();
      }
    };

    bootScanner().catch((err) => {
      if (!cancelled) {
        const msg =
          typeof err === 'string'
            ? err
            : err?.message || 'Camera permission denied or unavailable.';
        setCameraError(
          `${msg} Make sure camera permission is allowed (mobile browsers require HTTPS).`
        );
        setCameraActive(false);
      }
    });

    return () => {
      cancelled = true;
      if (started) {
        stopAndClear();
      }
    };
  }, [cameraActive, submitQrPayload]);

  const handleStartCamera = () => {
    setError('');
    setCameraError('');
    setConfirmation(null);
    processingRef.current = false;
    setCameraActive(true);
  };

  const handleStopCamera = () => {
    setCameraActive(false);
  };

  const handleManualSubmit = (e) => {
    e.preventDefault();
    submitQrPayload(qrPayload);
  };

  return (
    <div className="mx-auto max-w-lg space-y-4">
      <div className="flex items-center justify-between gap-2">
        <h1 className="text-xl font-bold text-slate-900">Student Boarding QR Check-In</h1>
        <div className="flex gap-2">
          <Link
            to="/student/track"
            className="rounded-lg border border-indigo-300 bg-white px-3 py-1.5 text-xs font-semibold text-indigo-700 hover:bg-indigo-50"
          >
            Live Tracking
          </Link>
          <Link
            to="/student"
            className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium hover:bg-slate-100"
          >
            Home
          </Link>
        </div>
      </div>

      {/* Live Camera QR Scanner */}
      <section className="rounded-xl border bg-white p-5 space-y-3">
        <div className="flex items-center justify-between gap-2">
          <h2 className="font-semibold text-slate-900">Scan Bus QR Code</h2>
          {!cameraActive ? (
            <button
              type="button"
              disabled={submitting}
              onClick={handleStartCamera}
              className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-50 cursor-pointer"
            >
              Open Camera Scanner
            </button>
          ) : (
            <button
              type="button"
              onClick={handleStopCamera}
              className="rounded-lg border border-red-300 bg-white px-3 py-1.5 text-xs font-semibold text-red-700 hover:bg-red-50 cursor-pointer"
            >
              Stop Camera
            </button>
          )}
        </div>

        <div
          id={READER_ELEMENT_ID}
          className={
            cameraActive
              ? 'w-full overflow-hidden rounded-lg border border-slate-200 bg-slate-950'
              : 'w-full'
          }
        />

        {!cameraActive && !cameraError && (
          <p className="text-xs text-slate-500">
            Scan the rotating 30-second QR code on any INBOUND or OUTBOUND bus serving your assigned
            stop (1 INBOUND + 1 OUTBOUND pass per day).
          </p>
        )}

        {cameraError && (
          <div className="rounded-lg border border-amber-200 bg-amber-50 p-3 text-xs text-amber-900">
            {cameraError}
          </div>
        )}
      </section>

      {submitting && (
        <div className="rounded-lg border border-indigo-200 bg-indigo-50 p-3 text-sm text-indigo-800">
          Verifying QR signature...
        </div>
      )}

      {error && (
        <div className="rounded-lg border border-red-200 bg-red-50 p-3.5 text-sm text-red-700">
          {error}
        </div>
      )}

      {confirmation && (
        <div className="rounded-xl border border-emerald-200 bg-emerald-50 p-4 text-sm text-emerald-900 space-y-1.5">
          <div className="flex flex-wrap items-center gap-1.5">
            <span className="font-bold">{confirmation.message}</span>
            <span className="rounded bg-emerald-200 px-1.5 py-0.5 text-[10px] font-bold text-emerald-950">
              {confirmation.direction}
            </span>
            {confirmation.replacement && (
              <span className="rounded bg-amber-100 px-1.5 py-0.5 text-[10px] font-bold text-amber-900">
                REPLACEMENT BUS
              </span>
            )}
          </div>
          <div>
            Trip <b>#{confirmation.tripId}</b> ({confirmation.routeCode}) · Bus{' '}
            <b>{confirmation.busNumber}</b>
          </div>
          <div className="text-xs text-emerald-800">
            Student: {confirmation.studentLoginId} ({confirmation.studentName}) · Method:{' '}
            <b>{confirmation.method}</b> · Occupancy: {confirmation.boardedCount}/
            {confirmation.busCapacity}
          </div>
        </div>
      )}

      {/* Dev / Fallback Manual Paste */}
      <details className="rounded-xl border bg-white p-4">
        <summary className="cursor-pointer text-xs font-semibold text-slate-600">
          Manual Payload Input (Desktop / Testing Fallback)
        </summary>
        <form onSubmit={handleManualSubmit} className="mt-3 space-y-2.5">
          <textarea
            required
            rows={2}
            placeholder="Paste payload e.g. 3|59936389|..."
            value={qrPayload}
            onChange={(e) => setQrPayload(e.target.value)}
            className="w-full rounded-lg border px-3 py-2 font-mono text-xs"
          />
          <button
            type="submit"
            disabled={submitting}
            className="w-full rounded-lg bg-slate-900 px-4 py-2 text-xs font-semibold text-white hover:bg-slate-800 disabled:opacity-50 cursor-pointer"
          >
            Submit Payload
          </button>
        </form>
      </details>
    </div>
  );
}