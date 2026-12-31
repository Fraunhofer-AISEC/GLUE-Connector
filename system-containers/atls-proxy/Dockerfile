FROM --platform=$BUILDPLATFORM golang:1.27@sha256:3e9fdd830830e9c6005d172aefd8a14aa1fd193c9975c6cb244b7810173f6d1a AS builder
ARG TARGETPLATFORM
ARG BUILDPLATFORM
WORKDIR /src
COPY . .
RUN CGO_ENABLED=0 GOOS=${TARGETPLATFORM%/*} GOARCH=${TARGETPLATFORM#*/} go build -trimpath -ldflags=-buildid= -tags nodefaults,socket,tpm,snp,sw .

# Some dependency seems to need cgo enabled, let's hope the image is still reproducible
FROM scratch
COPY --from=builder /src/atls-proxy /
EXPOSE 8080/tcp
ENTRYPOINT [ "/atls-proxy" ]
