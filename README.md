# MarketPulse (Android)

A native **Kotlin + Jetpack Compose** financial charting and market analysis terminal inspired by TradingView.

## Features Implemented
- **Interactive Charting (`FinancialChartCanvas`)**:
  - 9 Chart Types: Candlestick, Hollow Candles, OHLC Bars, Line, Area, Baseline, Heikin Ashi, Renko, Histogram.
  - 14 Timeframes (`1s`, `5s`, `1m`, `3m`, `5m`, `15m`, `30m`, `45m`, `1h`, `2h`, `4h`, `1D`, `1W`, `1M`), with live resampling for `5s` and `45m`.
  - Pinch-to-zoom, horizontal pan, Y-axis scale drag/reset, crosshair OHLCV HUD, current price & previous close lines, active alert & open position overlays, PNG chart snapshot export.
- **21 Technical Indicators (`IndicatorEngine`)**:
  - Trend: SMA, EMA, WMA, VWAP, Supertrend, Ichimoku Cloud, Parabolic SAR.
  - Momentum: RSI, MACD, Stochastic, CCI, ROC, Williams %R.
  - Volatility: Bollinger Bands, ATR, Keltner Channels, Donchian Channels.
  - Volume: Volume Bars, OBV, MFI, Volume MA.
  - Searchable indicator modal with parameter editing, custom colors, visibility toggling, and persistence.
- **18 Drawing Tools + Undo/Redo**:
  - Crosshair, Trend Line, Horizontal Line, Vertical Line, Ray, Extended Line, Parallel Channel, Rectangle, Circle, Brush, Text Annotation, Arrow Marker, Fibonacci Retracement/Extension/Fan, Price Range, Date Range, Measure Tool.
  - Magnet Mode (OHLC snapping), Stay in Drawing Mode, Lock Drawings, Hide Drawings, Clear All, Undo/Redo.
- **Multi-Chart Workspace**: Single, 2-Split, and 4-Grid layouts with Symbol Sync & Timeframe Sync toggles and save/restore workspace layouts.
- **Real-Time Market Data**:
  - **Crypto**: Live Binance REST historical klines + `wss://stream.binance.com:9443/ws` WebSocket kline stream with reconnect backoff (no API key required).
  - **News**: Live CryptoCompare financial/crypto news headlines + Finnhub news when configured.
  - **Stocks / Forex / Economic Calendar**: Finnhub REST integration when `FINNHUB_API_KEY` is configured in AI Studio Secrets; otherwise clearly labeled **DEMO MODE**.
- **Watchlists, Screeners & CSV Export**: Multiple watchlists with add/remove/reorder, Crypto/Stock/Forex screeners with sorting, custom filters, saved presets, and Storage Access Framework CSV export.
- **Price & Indicator Alerts**: Price above/below/crossing, 24h % move, and RSI(14) alerts evaluated continuously with in-app and Android system notifications.
- **Paper Trading Simulator**: Virtual $10,000 balance, Market & Limit orders, Buy/Long & Sell/Short, Stop-Loss & Take-Profit, 1x–20x leverage with risk warnings, 0.1% fee simulation, live unrealized/realized P&L, and transaction ledger.
- **Local Account & Preferences**: Salted SHA-256 local profile registration/login, password change, Android Photo Picker avatar upload, Dark/Light themes, and Room + DataStore persistence.

## Configuration (Optional API Keys)
Binance Crypto REST & WebSocket streams work live out of the box. For live Stocks, Forex, and Economic Calendar data from Finnhub, add `FINNHUB_API_KEY` in the **Secrets panel in AI Studio** (see `.env.example`).

## Verification Commands
```bash
gradle :app:compileDebugKotlin
gradle :app:testDebugUnitTest
```
